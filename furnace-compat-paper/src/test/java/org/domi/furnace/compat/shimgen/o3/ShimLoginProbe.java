package org.domi.furnace.compat.shimgen.o3;

import com.mojang.authlib.GameProfile;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.server.players.NameAndId;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.domi.furnace.test.FurnaceTestServer;

/** 접속 검사·접속 끝 — shim 쪽. {@link ShimLoginShellTest} 가 전체 껍데기 로더에 올려 부른다. 1.21.9 부터 검사는 결과만 돌려주고 이벤트를 부르지 않는다. */
public final class ShimLoginProbe {
    private ShimLoginProbe() {}

    private static final List<String> LOG = new java.util.concurrent.CopyOnWriteArrayList<>();

    private static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    private static NameAndId profile(String name) {
        return new NameAndId(UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)), name);
    }

    private static String login(net.minecraft.server.players.PlayerList list, NameAndId who) {
        var r = list.canPlayerLogin(new InetSocketAddress("127.0.0.1", 40000), who);
        return r.result() + " " + r.isAllowed() + " " + r.message().getString();
    }

    public static List<String> run() throws Exception {
        var jar = org.domi.furnace.compat.paper.fixtures.Jars.bukkit(java.nio.file.Files.createTempDirectory("login").resolve("order.jar"), "plugin.yml", """
                name: Order
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.OrderPlugin
                api-version: '1.21'
                """, org.domi.furnace.compat.paper.fixtures.OrderPlugin.class);
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var order = Bukkit.getPluginManager().getPlugin("Order");
            var listener = new org.bukkit.event.Listener() {};
            Bukkit.getPluginManager().registerEvent(PlayerLoginEvent.class, listener, org.bukkit.event.EventPriority.NORMAL,
                    (l, e) -> LOG.add("login " + ((PlayerLoginEvent) e).getPlayer().getName()), order);
            Bukkit.getPluginManager().registerEvent(PlayerKickEvent.class, listener, org.bukkit.event.EventPriority.NORMAL, (l, e) -> {
                var ev = (PlayerKickEvent) e;
                LOG.add("kick " + ev.getPlayer().getName() + " " + ev.getCause());
            }, order);
            var list = server.onGlobal(() -> ((CraftServer) Bukkit.getServer()).getHandle());

            check(out, "allowed", "ALLOWED true ", server.onGlobal(() -> login(list, profile("Fresh"))));

            server.onGlobal(() -> {
                var banned = profile("Banned");
                org.bukkit.ban.ProfileBanList bans = Bukkit.getBanList(BanList.Type.PROFILE);
                bans.addBan(Bukkit.createProfile(banned.id(), banned.name()), "no entry", (java.util.Date) null, "test");
                return null;
            });
            String banned = server.onGlobal(() -> login(list, profile("Banned")));
            check(out, "banned", true, banned.startsWith("KICK_BANNED false ") && banned.contains("no entry"));

            server.onGlobal(() -> { Bukkit.setWhitelist(true); return null; });
            check(out, "not on the whitelist", "KICK_WHITELIST false " + org.spigotmc.SpigotConfig.whitelistMessage, server.onGlobal(() -> login(list, profile("Stranger"))));
            server.onGlobal(() -> { Bukkit.setWhitelist(false); return null; });

            // 시험 서버에는 네트워크가 없어 setMaxPlayers 가 안 된다 — 서버가 읽는 설정 값을 바꾼다
            var props = server.internals().settings().get();
            var maxField = props.getClass().getField("maxPlayers");
            maxField.setAccessible(true);
            int max = maxField.getInt(props);
            maxField.setInt(props, 0);
            check(out, "full", "KICK_FULL false " + org.spigotmc.SpigotConfig.serverFullMessage, server.onGlobal(() -> login(list, profile("Late"))));
            maxField.setInt(props, max);
            check(out, "the check itself fires no event", List.of(), List.copyOf(LOG));

            var a = server.join("Twice");
            server.awaitPlayersTicking();
            LOG.clear();
            check(out, "nobody else", false, server.onGlobal(() -> list.disconnectAllPlayersWithProfile(new GameProfile(new UUID(9, 9), "Other"))));
            check(out, "same account again", true, server.onGlobal(() -> list.disconnectAllPlayersWithProfile(new GameProfile(a.uuid(), "Twice"))));
            server.tickUntil(() -> Bukkit.getPlayer(a.uuid()) == null, "old connection left");
            check(out, "old one is kicked", "kick Twice DUPLICATE_LOGIN", LOG.isEmpty() ? "" : LOG.get(0));
        } catch (Throwable t) {
            var trace = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(trace));
            out.add(trace.toString());
        } finally {
            server.close();
        }
        return out;
    }
}
