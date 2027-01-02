// 요청을 실제 서버에 적용한다(바닐라 methods.*Service 와 internalapi.*). 여기 메서드는 네트워크 스레드에서 불린다 — 서버 상태는 main() 으로
// 전역 스레드에 넘겨서만 읽고 쓰고, 이름·UUID 조회(느릴 수 있다)는 넘기기 전에 끝낸다.
package org.domi.furnace.server.management;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.event.player.PlayerGameModeChangeEvent;
import org.domi.furnace.api.event.player.PlayerKickEvent;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.builtin.PlayerListCommands;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.protocol.play.Disconnect;
import org.domi.furnace.server.players.GameProfile;
import org.domi.furnace.server.players.IpBanListEntry;
import org.domi.furnace.server.players.PlayerLists;
import org.domi.furnace.server.players.ServerOpListEntry;
import org.domi.furnace.server.players.UserBanListEntry;
import org.domi.furnace.server.players.UserWhiteListEntry;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.GameRules;

@VanillaPort({"net.minecraft.server.jsonrpc.methods.AllowlistService", "net.minecraft.server.jsonrpc.methods.BanlistService",
        "net.minecraft.server.jsonrpc.methods.IpBanlistService", "net.minecraft.server.jsonrpc.methods.OperatorService",
        "net.minecraft.server.jsonrpc.methods.PlayerService", "net.minecraft.server.jsonrpc.methods.ServerStateService",
        "net.minecraft.server.jsonrpc.methods.ServerSettingsService", "net.minecraft.server.jsonrpc.methods.GameRulesService",
        "net.minecraft.server.jsonrpc.internalapi.MinecraftApi"})
final class ManagementApi {

    private static final Logger log = LoggerFactory.getLogger("net.minecraft.server.jsonrpc.JsonRpcLogger");
    private static final String BAN_SOURCE = "Management server";

    private final ServerCore core;
    /** 서버가 접속을 받을 준비가 됐다. 그 전에 온 요청은 바닐라처럼 준비될 때까지 기다린다(server/status 만 바로 답한다). */
    private final CompletableFuture<Void> ready = new CompletableFuture<>();
    private final CompletableFuture<Void> closed = new CompletableFuture<>();

    ManagementApi(ServerCore core) { this.core = core; }

    void ready() { ready.complete(null); }

    boolean isReady() { return ready.isDone(); }

    void close() { closed.complete(null); }

    /** 바닐라 JsonRpcLogger. */
    static void log(int client, String message, Object... args) {
        Object[] all = new Object[args.length + 1];
        all[0] = client;
        System.arraycopy(args, 0, all, 1, args.length);
        log.info("RPC Connection #{}: " + message, all);
    }

    /** 전역 스레드에서 돌리고 결과를 기다린다. 서버가 닫히면 기다림을 그만둔다(전역 스레드가 멈춰 끝나지 않을 수 있다). */
    <T> T main(Supplier<T> task) {
        await(ready);
        CompletableFuture<T> result = core.scheduler().global().submit(task);
        await(result);
        return result.join();
    }

    /** future 가 끝날 때까지(또는 서버가 닫힐 때까지) 기다린다. 던진 예외는 감싸지 않고 다시 던진다. */
    private void await(CompletableFuture<?> future) {
        try {
            CompletableFuture.anyOf(future, closed).join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error x) throw x;
            throw e;
        }
        if (!future.isDone()) throw new IllegalStateException("the server is stopping");
    }

    // ------------------------------------------------------------------ 사람 찾기

    /**
     * 바닐라 MinecraftPlayerListService.getUser: id 가 있으면 사용자 캐시, 없으면 세션 서버. id 가 없으면 이름(캐시·조회). 못 찾은 것은 건너뛴다.
     * 게임 스레드 밖(네트워크 스레드)에서 부른다 — 조회가 틱을 막지 않는다.
     */
    private Optional<GameProfile> user(Dtos.Player p) {
        await(ready);
        // 서버가 꺼지는 중이면 남은 조회를 하지 않는다 — 네트워크 스레드가 잡혀 있으면 종료 순서가 밀린다
        if (closed.isDone()) throw new IllegalStateException("the server is stopping");
        if (p.id().isPresent()) {
            UUID id = p.id().get();
            Optional<GameProfile> cached = core.profileCache().get(id);
            if (cached.isPresent()) return cached;
            var lookup = core.sessionService().fetchProfile(id);
            CompletableFuture.anyOf(lookup, closed).exceptionally(e -> null).join();
            if (closed.isDone()) throw new IllegalStateException("the server is stopping");
            return lookup.isCompletedExceptionally() ? Optional.empty() : lookup.join();
        }
        return p.name().flatMap(core.profileCache()::get);
    }

    private static String key(GameProfile p) { return p.id() + "/" + p.name(); }

    /** 목록 비교용 — 프로필은 id·이름이 같으면 같다(바닐라 NameAndId). */
    private Map<String, GameProfile> users(List<Dtos.Player> players) {
        Map<String, GameProfile> out = new LinkedHashMap<>();
        for (Dtos.Player p : players) user(p).ifPresent(u -> out.put(key(u), u));
        return out;
    }

    private static List<Dtos.Player> players(JsonElement value) { return Params.list(Dtos.Player::decode).apply(value); }

    private Player online(Dtos.Player p) {
        if (p.id().isPresent()) return core.playerByUuid(p.id().get());
        return p.name().map(core::playerByName).orElse(null);
    }

    private static void disconnect(Player p, Text reason, PlayerKickEvent.Cause cause) {
        p.kick(new Disconnect(reason), cause);
    }

    private PlayerLists lists() { return core.lists(); }

    // ------------------------------------------------------------------ 허용 목록

    private JsonArray allowlistJson() {
        JsonArray a = new JsonArray();
        for (var e : lists().getWhiteList().getEntries()) if (e.getUser() != null) a.add(Dtos.Player.of(e.getUser()).json());
        return a;
    }

    JsonElement allowlist(int client) { return main(this::allowlistJson); }

    private void allow(int client, GameProfile user) {
        log(client, "Add player '{}' to allowlist", user.name());
        lists().getWhiteList().add(new UserWhiteListEntry(user));
    }

    private void disallow(int client, GameProfile user) {
        log(client, "Remove player '{}' from allowlist", user.name());
        lists().getWhiteList().remove(user);
    }

    private void kickUnlisted(int client) {
        log(client, "Kick unlisted players");
        PlayerListCommands.kickUnlistedPlayers(core);
    }

    JsonElement allowlistAdd(int client, JsonElement value) {
        var users = new ArrayList<GameProfile>();
        for (var p : players(value)) user(p).ifPresent(users::add);
        return main(() -> {
            users.forEach(u -> allow(client, u));
            return allowlistJson();
        });
    }

    JsonElement allowlistRemove(int client, JsonElement value) {
        var users = new ArrayList<GameProfile>();
        for (var p : players(value)) user(p).ifPresent(users::add);
        return main(() -> {
            users.forEach(u -> disallow(client, u));
            kickUnlisted(client);
            return allowlistJson();
        });
    }

    JsonElement allowlistSet(int client, JsonElement value) {
        Map<String, GameProfile> wanted = users(players(value));
        return main(() -> {
            Map<String, GameProfile> now = new LinkedHashMap<>();
            for (var e : lists().getWhiteList().getEntries()) if (e.getUser() != null) now.put(key(e.getUser()), e.getUser());
            now.forEach((k, u) -> { if (!wanted.containsKey(k)) disallow(client, u); });
            wanted.forEach((k, u) -> { if (!now.containsKey(k)) allow(client, u); });
            kickUnlisted(client);
            return allowlistJson();
        });
    }

    JsonElement allowlistClear(int client) {
        return main(() -> {
            log(client, "Clear allowlist");
            lists().getWhiteList().clear();
            return allowlistJson();
        });
    }

    // ------------------------------------------------------------------ 밴

    /** 조회까지 끝낸 밴 하나. */
    private record Ban(GameProfile user, UserBanListEntry entry) {}

    private JsonArray bansJson() {
        JsonArray a = new JsonArray();
        for (var e : lists().getBans().getEntries()) if (e.getUser() != null) a.add(Dtos.UserBan.of(e).json());
        return a;
    }

    JsonElement bans(int client) { return main(this::bansJson); }

    private List<Ban> resolveBans(JsonElement value) {
        List<Ban> out = new ArrayList<>();
        for (Dtos.UserBan dto : Params.list(Dtos.UserBan::decode).apply(value)) {
            user(dto.player()).ifPresent(u -> out.add(new Ban(u, new UserBanListEntry(u, null, dto.source().orElse(BAN_SOURCE),
                    dto.expires().map(java.util.Date::from).orElse(null), dto.reason().orElse(null)))));
        }
        return out;
    }

    private void ban(int client, Ban ban) {
        String reason = ban.entry.getReason();
        log(client, "Add player '{}' to banlist. Reason: '{}'", ban.user.name(), reason == null ? "Banned by an operator." : reason);
        lists().getBans().add(ban.entry);
        Player p = core.playerByUuid(ban.user.id());
        if (p != null) disconnect(p, Text.translatable("multiplayer.disconnect.banned"), PlayerKickEvent.Cause.BANNED);
    }

    private void unban(int client, GameProfile user) {
        log(client, "Remove player '{}' from banlist", user.name());
        lists().getBans().remove(user);
    }

    JsonElement bansAdd(int client, JsonElement value) {
        List<Ban> bans = resolveBans(value);
        return main(() -> {
            bans.forEach(b -> ban(client, b));
            return bansJson();
        });
    }

    JsonElement bansRemove(int client, JsonElement value) {
        var users = new ArrayList<GameProfile>();
        for (var p : players(value)) user(p).ifPresent(users::add);
        return main(() -> {
            users.forEach(u -> unban(client, u));
            return bansJson();
        });
    }

    private static List<Object> same(GameProfile user, UserBanListEntry e) {
        return java.util.Arrays.asList(key(user), e.getReason(), e.getSource(), e.getExpires() == null ? null : e.getExpires().toInstant());
    }

    JsonElement bansSet(int client, JsonElement value) {
        List<Ban> bans = resolveBans(value);
        return main(() -> {
            Map<List<Object>, Ban> wanted = new LinkedHashMap<>();
            bans.forEach(b -> wanted.put(same(b.user, b.entry), b));
            Map<List<Object>, GameProfile> now = new LinkedHashMap<>();
            for (var e : lists().getBans().getEntries()) if (e.getUser() != null) now.put(same(e.getUser(), e), e.getUser());
            now.forEach((k, u) -> { if (!wanted.containsKey(k)) unban(client, u); });
            wanted.forEach((k, b) -> { if (!now.containsKey(k)) ban(client, b); });
            return bansJson();
        });
    }

    JsonElement bansClear(int client) {
        return main(() -> {
            lists().getBans().clear();
            return bansJson();
        });
    }

    // ------------------------------------------------------------------ IP 밴

    private JsonArray ipBansJson() {
        JsonArray a = new JsonArray();
        for (var e : lists().getIpBans().getEntries()) a.add(Dtos.IpBan.of(e).json());
        return a;
    }

    JsonElement ipBans(int client) { return main(this::ipBansJson); }

    private static IpBanListEntry ipEntry(String ip, Optional<String> reason, Optional<String> source, Optional<Instant> expires) {
        return new IpBanListEntry(ip, null, source.orElse(BAN_SOURCE), expires.map(java.util.Date::from).orElse(null), reason.orElse(null));
    }

    private void banIp(int client, IpBanListEntry entry) {
        log(client, "Add ip '{}' to ban list", entry.getUser());
        lists().getIpBans().add(entry);
    }

    private void unbanIp(int client, String ip) {
        log(client, "Remove ip '{}' from ban list", ip);
        lists().getIpBans().remove(ip);
    }

    private void disconnectAddress(String ip) {
        for (Player p : List.copyOf(core.players())) {
            if (ip.equals(p.ipAddress())) {
                disconnect(p, Text.translatable("multiplayer.disconnect.ip_banned"), PlayerKickEvent.Cause.IP_BANNED);
            }
        }
    }

    JsonElement ipBansAdd(int client, JsonElement value) {
        var dtos = Params.list(Dtos.IncomingIpBan::decode).apply(value);
        return main(() -> {
            for (var dto : dtos) {
                String ip = dto.ip().filter(IpAddresses::isValid).orElse(null);
                if (ip == null && dto.player().isPresent()) {
                    Player p = online(dto.player().get());
                    if (p != null) ip = p.ipAddress();
                }
                if (ip == null) continue;
                banIp(client, ipEntry(ip, dto.reason(), dto.source(), dto.expires()));
                disconnectAddress(ip);
            }
            return ipBansJson();
        });
    }

    JsonElement ipBansRemove(int client, JsonElement value) {
        var ips = Params.list(Params::string).apply(value);
        return main(() -> {
            ips.forEach(ip -> unbanIp(client, ip));
            return ipBansJson();
        });
    }

    private static List<Object> same(IpBanListEntry e) {
        return java.util.Arrays.asList(e.getUser(), e.getReason(), e.getSource(), e.getExpires() == null ? null : e.getExpires().toInstant());
    }

    JsonElement ipBansSet(int client, JsonElement value) {
        var dtos = Params.list(Dtos.IpBan::decode).apply(value);
        return main(() -> {
            Map<List<Object>, IpBanListEntry> wanted = new LinkedHashMap<>();
            for (var dto : dtos) {
                if (!IpAddresses.isValid(dto.ip())) continue;
                var e = ipEntry(dto.ip(), dto.reason(), dto.source(), dto.expires());
                wanted.put(same(e), e);
            }
            Map<List<Object>, String> now = new LinkedHashMap<>();
            for (var e : lists().getIpBans().getEntries()) now.put(same(e), e.getUser());
            now.forEach((k, ip) -> { if (!wanted.containsKey(k)) unbanIp(client, ip); });
            Set<String> added = new LinkedHashSet<>();
            wanted.forEach((k, e) -> {
                if (now.containsKey(k)) return;
                banIp(client, e);
                added.add(e.getUser());
            });
            added.forEach(this::disconnectAddress);
            return ipBansJson();
        });
    }

    JsonElement ipBansClear(int client) {
        return main(() -> {
            log(client, "Clear ip ban list");
            lists().getIpBans().clear();
            return ipBansJson();
        });
    }

    // ------------------------------------------------------------------ 운영자

    private JsonArray operatorsJson() {
        JsonArray a = new JsonArray();
        for (var e : lists().getOps().getEntries()) if (e.getUser() != null) a.add(Dtos.Operator.of(e).json());
        return a;
    }

    JsonElement operators(int client) { return main(this::operatorsJson); }

    private record Op(GameProfile user, Optional<Integer> level, Optional<Boolean> bypass) {}

    private List<Op> resolveOps(JsonElement value) {
        List<Op> out = new ArrayList<>();
        for (var dto : Params.list(Dtos.Operator::decode).apply(value)) {
            user(dto.player()).ifPresent(u -> out.add(new Op(u, dto.permissionLevel(), dto.bypassesPlayerLimit())));
        }
        return out;
    }

    private void op(int client, Op op) {
        log(client, "Op '{}'", op.user.name());
        var ops = lists().getOps();
        ops.add(new ServerOpListEntry(op.user, op.level.orElse(core.operatorUserPermissionLevel()),
                op.bypass.orElseGet(() -> ops.canBypassPlayerLimit(op.user))));
        permissionChanged(op.user);
    }

    private void deop(int client, GameProfile user) {
        log(client, "Deop '{}'", user.name());
        if (!lists().isOp(user)) return;
        lists().getOps().remove(user);
        permissionChanged(user);
    }

    private void permissionChanged(GameProfile user) {
        Player p = core.playerByUuid(user.id());
        if (p != null) core.sendPlayerPermissionLevel(p);
    }

    JsonElement operatorsAdd(int client, JsonElement value) {
        List<Op> ops = resolveOps(value);
        return main(() -> {
            ops.forEach(o -> op(client, o));
            return operatorsJson();
        });
    }

    JsonElement operatorsRemove(int client, JsonElement value) {
        var users = new ArrayList<GameProfile>();
        for (var p : players(value)) user(p).ifPresent(users::add);
        return main(() -> {
            users.forEach(u -> deop(client, u));
            return operatorsJson();
        });
    }

    JsonElement operatorsSet(int client, JsonElement value) {
        List<Op> ops = resolveOps(value);
        return main(() -> {
            Map<List<Object>, Op> wanted = new LinkedHashMap<>();
            ops.forEach(o -> wanted.put(java.util.Arrays.asList(key(o.user), o.level.orElse(null), o.bypass.orElse(null)), o));
            Map<List<Object>, GameProfile> now = new LinkedHashMap<>();
            for (var e : lists().getOps().getEntries()) {
                if (e.getUser() != null) now.put(java.util.Arrays.asList(key(e.getUser()), e.getLevel(), e.getBypassesPlayerLimit()), e.getUser());
            }
            now.forEach((k, u) -> { if (!wanted.containsKey(k)) deop(client, u); });
            wanted.forEach((k, o) -> { if (!now.containsKey(k)) op(client, o); });
            return operatorsJson();
        });
    }

    JsonElement operatorsClear(int client) {
        return main(() -> {
            log(client, "Clear operator list");
            lists().getOps().clear();
            return operatorsJson();
        });
    }

    // ------------------------------------------------------------------ 접속자·서버 상태

    private JsonArray playersJson() {
        JsonArray a = new JsonArray();
        for (Player p : core.players()) a.add(Dtos.Player.of(ServerCore.profileOf(p)).json());
        return a;
    }

    JsonElement players(int client) { return main(this::playersJson); }

    JsonElement kick(int client, JsonElement value) {
        var kicks = Params.list(Dtos.Kick::decode).apply(value);
        return main(() -> {
            JsonArray kicked = new JsonArray();
            for (var kick : kicks) {
                Player p = online(kick.player());
                if (p == null) continue;
                log(client, "Remove player '{}'", p.name());
                disconnect(p, kick.message().flatMap(Dtos.Message::text).orElse(Text.translatable("multiplayer.disconnect.kicked")),
                        PlayerKickEvent.Cause.KICK_COMMAND);
                kicked.add(kick.player().json());
            }
            return kicked;
        });
    }

    private static JsonObject state(boolean started, JsonArray players) {
        JsonObject o = new JsonObject();
        o.addProperty("started", started);
        if (!players.isEmpty()) o.add("players", players);
        JsonObject version = new JsonObject();
        version.addProperty("name", GameVersion.MINECRAFT);
        version.addProperty("protocol", GameVersion.PROTOCOL);
        o.add("version", version);
        return o;
    }

    /** 게임 스레드에서 지금 상태(server/status·상태 알림). */
    JsonObject stateNow() { return state(true, playersJson()); }

    JsonElement status(int client) {
        return isReady() ? main(this::stateNow) : state(false, new JsonArray());
    }

    JsonElement save(int client, JsonElement value) {
        boolean flush = Params.bool(value);
        log(client, "Save everything. SuppressLogs: {}, flush: {}, force: {}", true, flush, true);
        // 저장은 전역 스레드에서 시작만 하고 기다림은 여기(네트워크 스레드)에서 한다
        CompletableFuture<Void> saving = main(() -> new CompletableFuture<?>[] {core.saveAllAsync(flush)})[0].thenAccept(x -> {});
        try {
            await(saving);
        } catch (RuntimeException e) {
            log.error("Failed to save the server", e);
            return new JsonPrimitive(false);
        }
        return new JsonPrimitive(true);
    }

    JsonElement stop(int client) {
        return main(() -> {
            log(client, "Halt server. WaitForShutdown: {}", false);
            core.halt();
            return new JsonPrimitive(true);
        });
    }

    JsonElement systemMessage(int client, JsonElement value) {
        var message = Dtos.SystemMessage.decode(value);
        return main(() -> {
            Text text = message.message().text().orElse(null);
            if (text == null) return new JsonPrimitive(false);
            if (message.receivingPlayers().isPresent()) {
                var receivers = message.receivingPlayers().get();
                if (receivers.isEmpty()) return new JsonPrimitive(false);
                for (var dto : receivers) {
                    Player p = online(dto);
                    if (p != null) p.sendSystemMessage(text, message.overlay());
                }
            } else {
                log(client, "Broadcast system message (overlay: {}): '{}'", message.overlay(), text.getString());
                for (Player p : core.players()) p.sendSystemMessage(text, message.overlay());
            }
            return new JsonPrimitive(true);
        });
    }

    // ------------------------------------------------------------------ 게임 규칙

    private static Dtos.Rule typed(GameRules.Rule r, int value) {
        return new Dtos.Rule(r.name(), GameRules.serialize(r, value), r.isBoolean() ? "boolean" : "integer");
    }

    JsonElement gameRules(int client) {
        return main(() -> {
            JsonArray a = new JsonArray();
            for (GameRules.Rule r : GameRules.RULES.values()) {
                if (r.available()) a.add(typed(r, core.gameRules().raw(r.name())).json());
            }
            return a;
        });
    }

    JsonElement updateGameRule(int client, JsonElement value) {
        var update = Dtos.UntypedRule.decode(value);
        return main(() -> {
            GameRules.Rule r = GameRules.RULES.get(update.key());
            if (r == null || !r.available()) throw RpcError.invalidParams("Game rule '" + update.key() + "' does not exist");
            String before = GameRules.serialize(r, core.gameRules().raw(r.name()));
            core.setGameRuleEverywhere(r.name(), r.isBoolean() ? (Boolean.parseBoolean(update.value()) ? 1 : 0) : Integer.parseInt(update.value()));
            Dtos.Rule after = typed(r, core.gameRules().raw(r.name()));
            log(client, "Game rule '{}' updated from '{}' to '{}'", after.key(), before, after.value());
            return after.json();
        });
    }

    // ------------------------------------------------------------------ 설정

    /** server.properties 의 값 하나를 바꾸고 파일에 쓴다(전역 스레드). */
    private void property(String key, Object value) {
        core.settings().update(p -> {
            Properties copy = p.cloneProperties();
            copy.put(key, String.valueOf(value));
            return copy;
        });
    }

    /** serversettings/이름 읽기·쓰기 한 쌍. */
    record Setting<T>(String name, String getDescription, String setDescription, String result, String param, Schema schema,
                      java.util.function.Function<JsonElement, T> decode, java.util.function.Function<T, JsonElement> encode,
                      Supplier<T> get, java.util.function.Consumer<T> set, String change) {

        JsonElement read(ManagementApi api) { return api.main(() -> encode.apply(get.get())); }

        JsonElement write(ManagementApi api, int client, JsonElement value) {
            T v = decode.apply(value);
            return api.main(() -> {
                log(client, change, get.get(), v);
                set.accept(v);
                return encode.apply(get.get());
            });
        }
    }

    private static Setting<Boolean> flag(String name, String get, String set, String result, String param,
                                         Supplier<Boolean> getter, java.util.function.Consumer<Boolean> setter, String change) {
        return new Setting<>(name, get, set, result, param, Schema.BOOL, Params::bool, JsonPrimitive::new, getter, setter, change);
    }

    private static Setting<Integer> number(String name, String get, String set, String result, String param,
                                           Supplier<Integer> getter, java.util.function.Consumer<Integer> setter, String change) {
        return new Setting<>(name, get, set, result, param, Schema.INT, Params::integer, JsonPrimitive::new, getter, setter, change);
    }

    /** 바닐라 enforceGameTypeForPlayers — force-gamemode 면 접속자를 기본 게임 모드로. */
    private void forceGameModes() {
        GameMode forced = core.forcedGameMode();
        if (forced == null) return;
        for (Player p : core.players()) p.vitals().setGameMode(forced, PlayerGameModeChangeEvent.Cause.DEFAULT_GAMEMODE, m -> {});
    }

    List<Setting<?>> settings() {
        var props = (Supplier<org.domi.furnace.server.config.ServerProperties>) () -> core.settings().get();
        List<Setting<?>> out = new ArrayList<>();
        out.add(flag("autosave", "Get whether automatic world saving is enabled on the server",
                "Enable or disable automatic world saving on the server", "enabled", "enable",
                core::autosaveEnabled, core::autosaveEnabled, "Update autosave from {} to {}"));
        out.add(new Setting<Difficulty>("difficulty", "Get the current difficulty level of the server",
                "Set the difficulty level of the server", "difficulty", "difficulty", Schema.DIFFICULTY,
                v -> Params.named(v, Difficulty.values(), Difficulty::key), v -> new JsonPrimitive(v.key()),
                () -> core.difficulty("minecraft:overworld"),
                v -> {
                    property("difficulty", v.key());
                    core.setDifficulty(v, true);
                }, "Update difficulty from '{}' to '{}'"));
        out.add(flag("enforce_allowlist", "Get whether allowlist enforcement is enabled (kicks players immediately when removed from allowlist)",
                "Enable or disable allowlist enforcement (when enabled, players are kicked immediately upon removal from allowlist)",
                "enforced", "enforce", core::enforceWhitelist,
                v -> {
                    property("enforce-whitelist", v);
                    core.enforceWhitelist(v);
                    PlayerListCommands.kickUnlistedPlayers(core);
                }, "Update enforce allowlist from {} to {}"));
        out.add(flag("use_allowlist", "Get whether the allowlist is enabled on the server",
                "Enable or disable the allowlist on the server (controls whether only allowlisted players can join)", "used", "use",
                () -> lists().isUsingWhitelist(),
                v -> {
                    lists().setUsingWhiteList(v);
                    PlayerListCommands.kickUnlistedPlayers(core);
                }, "Update using allowlist from {} to {}"));
        out.add(number("max_players", "Get the maximum number of players allowed to connect to the server",
                "Set the maximum number of players allowed to connect to the server", "max", "max", core::maxPlayers,
                v -> {
                    property("max-players", v);
                    core.maxPlayers(v);
                }, "Update max players from {} to {}"));
        out.add(number("pause_when_empty_seconds", "Get the number of seconds before the game is automatically paused when no players are online",
                "Set the number of seconds before the game is automatically paused when no players are online", "seconds", "seconds",
                () -> core.idlePause() != null ? core.idlePause().seconds() : props.get().pauseWhenEmptySeconds,
                v -> {
                    property("pause-when-empty-seconds", v);
                    if (core.idlePause() != null) core.idlePause().seconds(v);
                }, "Update pause when empty from {} seconds to {} seconds"));
        out.add(number("player_idle_timeout", "Get the number of seconds before idle players are automatically kicked from the server",
                "Set the number of seconds before idle players are automatically kicked from the server", "seconds", "seconds",
                () -> props.get().playerIdleTimeout.get(), v -> property("player-idle-timeout", v),
                "Update player idle timeout from {} minutes to {} minutes"));
        out.add(flag("allow_flight", "Get whether flight is allowed for players in Survival mode",
                "Allow or disallow flight for players in Survival mode", "allowed", "allow", core::allowFlight,
                v -> {
                    property("allow-flight", v);
                    core.allowFlight(v);
                }, "Update allow flight from {} to {}"));
        out.add(new Setting<String>("motd", "Get the server's message of the day displayed to players",
                "Set the server's message of the day displayed to players", "message", "message", Schema.STRING,
                Params::string, JsonPrimitive::new, core::motdRaw,
                v -> {
                    property("motd", v);
                    core.motdRaw(v);
                }, "Update MOTD from '{}' to '{}'"));
        out.add(number("spawn_protection_radius", "Get the spawn protection radius in blocks (only operators can edit within this area)",
                "Set the spawn protection radius in blocks (only operators can edit within this area)", "radius", "radius",
                () -> props.get().spawnProtection, v -> property("spawn-protection", v), "Update spawn protection radius from {} to {}"));
        out.add(flag("force_game_mode", "Get whether players are forced to use the server's default game mode",
                "Enable or disable forcing players to use the server's default game mode", "forced", "force",
                () -> props.get().forceGameMode,
                v -> {
                    property("force-gamemode", v);
                    forceGameModes();
                }, "Update force game mode from {} to {}"));
        out.add(new Setting<GameMode>("game_mode", "Get the server's default game mode", "Set the server's default game mode",
                "mode", "mode", Schema.GAME_TYPE, v -> Params.named(v, GameMode.values(), GameMode::key), v -> new JsonPrimitive(v.key()),
                () -> props.get().gameMode,
                v -> {
                    property("gamemode", v.key());
                    core.setDefaultGameMode(v);
                    forceGameModes();
                }, "Update game mode from '{}' to '{}'"));
        out.add(number("view_distance", "Get the server's view distance in chunks", "Set the server's view distance in chunks",
                "distance", "distance", () -> props.get().viewDistance,
                v -> {
                    property("view-distance", v);
                    core.setViewDistance(v);
                }, "Update view distance from {} to {}"));
        out.add(number("simulation_distance", "Get the server's simulation distance in chunks",
                "Set the server's simulation distance in chunks", "distance", "distance", () -> props.get().simulationDistance,
                v -> {
                    property("simulation-distance", v);
                    core.setSimulationDistance(v);
                }, "Update simulation distance from {} to {}"));
        out.add(flag("accept_transfers", "Get whether the server accepts player transfers from other servers",
                "Enable or disable accepting player transfers from other servers", "accepted", "accept",
                () -> props.get().acceptsTransfers,
                v -> {
                    property("accepts-transfers", v);
                    if (core.login() != null) core.login().acceptsTransfers(v);
                }, "Update accepts transfers from {} to {}"));
        out.add(number("status_heartbeat_interval", "Get the interval in seconds between server status heartbeats",
                "Set the interval in seconds between server status heartbeats", "seconds", "seconds",
                () -> props.get().statusHeartbeatInterval, v -> property("status-heartbeat-interval", v),
                "Update status heartbeat interval from {} to {}"));
        out.add(number("operator_user_permission_level", "Get default operator permission level", "Set default operator permission level",
                "level", "level", core::operatorUserPermissionLevel, v -> property("op-permission-level", v),
                "Update operator user permission level from {} to {}"));
        out.add(flag("hide_online_players", "Get whether the server hides online player information from status queries",
                "Enable or disable hiding online player information from status queries", "hidden", "hide",
                () -> props.get().hideOnlinePlayers,
                v -> {
                    property("hide-online-players", v);
                    if (core.login() != null) core.login().hideOnlinePlayers(v);
                }, "Update hides online players from {} to {}"));
        out.add(flag("status_replies", "Get whether the server responds to connection status requests",
                "Enable or disable the server responding to connection status requests", "enabled", "enable",
                () -> props.get().enableStatus,
                v -> {
                    property("enable-status", v);
                    if (core.login() != null) core.login().enableStatus(v);
                }, "Update replies to status from {} to {}"));
        out.add(number("entity_broadcast_range", "Get the entity broadcast range as a percentage",
                "Set the entity broadcast range as a percentage", "percentage_points", "percentage_points",
                () -> props.get().entityBroadcastRangePercentage, v -> property("entity-broadcast-range-percentage", v),
                "Update entity broadcast range percentage from {}% to {}%"));
        return out;
    }
}
