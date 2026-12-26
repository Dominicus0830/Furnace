package net.minecraft.server.players;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;

/**
 * 접속자 목록 shim(Mojang 이름, 바닐라 1.21.1 모양 — 플러그인이 쓰는 멤버만, 2번 묶음). 상태를 따로 들지 않고 부를 때마다 Furnace 의 접속자에서 만든다.
 * <p>
 * 바닐라·Paper 의 {@link #getPlayers()} 는 주 스레드에서만 바뀌는 안쪽 리스트 그 자체다. Furnace 에는 주 스레드가 없고 접속·퇴장이 다른 스레드에서
 * 일어나므로, 그 순간의 사본(바꿀 수 없는 리스트)을 준다 — 쥔 채 두면 나중 변화는 보이지 않고, 고치려 하면 UnsupportedOperationException.
 */
class PlayerList {

    protected PlayerList() {}

    public MinecraftServer getServer() { return MinecraftServer.getServer(); }

    /** Paper placeNewPlayer: 플러그인이 만든 플레이어를 접속시킨다({@link ServerPlayer#furnacePlace}). */
    public void placeNewPlayer(net.minecraft.network.Connection connection, ServerPlayer player) {
        java.util.Objects.requireNonNull(player, "player");
        player.furnacePlace(connection);
    }

    /** 지금 접속한 플레이어들(접속 순서와 무관한 서버 순서)의 사본. */
    public List<ServerPlayer> getPlayers() {
        List<ServerPlayer> out = new ArrayList<>();
        for (org.bukkit.entity.Player p : CraftServer.INSTANCE.getOnlinePlayers()) out.add(((CraftPlayer) p).getHandle());
        return List.copyOf(out);
    }

    /** 접속한 플레이어만(바닐라 playersByUUID). */
    public ServerPlayer getPlayer(UUID id) {
        org.bukkit.entity.Player p = CraftServer.INSTANCE.getPlayer(id);
        return p != null && p.isOnline() ? ((CraftPlayer) p).getHandle() : null;
    }

    /** 이름은 대소문자를 가리지 않는다(Paper playersByName 은 소문자 열쇠). */
    public ServerPlayer getPlayerByName(String name) {
        org.bukkit.entity.Player p = CraftServer.INSTANCE.getPlayerExact(name);
        return p != null ? ((CraftPlayer) p).getHandle() : null;
    }

    /** Paper: WhitelistToggleEvent 를 내고(결과는 안 본다) 허용 목록 사용을 켜고 끈다 — Bukkit setWhitelist 와 같은 길. */
    public void setUsingWhiteList(boolean value) { CraftServer.INSTANCE.setWhitelist(value); }

    public int getPlayerCount() { return CraftServer.INSTANCE.getOnlinePlayers().size(); }

    /** 바닐라 saveAll: 접속자를 모두 저장한다. */
    public void saveAll() { CraftServer.INSTANCE.savePlayers(); }

    public int getMaxPlayers() { return CraftServer.INSTANCE.getMaxPlayers(); }

    /** 바닐라: 콘솔에 한 줄, 그리고 모든 접속자에게(overlay 면 액션바 자리). */
    public void broadcastSystemMessage(Component message, boolean overlay) { broadcastSystemMessage(message, p -> message, overlay); }

    /** 바닐라: 콘솔에는 원래 문장, 플레이어마다 함수가 준 문장(null 이면 그 플레이어는 건너뛴다). */
    public void broadcastSystemMessage(Component message, Function<ServerPlayer, Component> playerMessage, boolean overlay) {
        getServer().sendSystemMessage(message);
        for (ServerPlayer p : getPlayers()) {
            Component m = playerMessage.apply(p);
            if (m != null) p.sendSystemMessage(m, overlay);
        }
    }

    /**
     * Paper: 권한 단계 엔티티 이벤트(24 + 단계, 0~4 로 자름)를 보내고, recalculatePermissions 면 Bukkit 권한을 다시 계산해 명령 트리를 다시 보낸다.
     * 단계 없는 형태들(Paper 몸통)은 서버가 보는 OP 단계로 이것을 부른다.
     */
    public void sendPlayerPermissionLevel(ServerPlayer player, int level, boolean recalculatePermissions) {
        CraftPlayer p = player.getBukkitEntity();
        p.sendOpLevel((byte) Math.max(0, Math.min(4, level)));
        if (recalculatePermissions) {
            p.recalculatePermissions();
            p.updateCommands();
        }
    }

    /** 바닐라 save: 그 플레이어의 자료를 저장한다. */
    public void save(ServerPlayer player) { player.getBukkitEntity().saveData(); }

    /** Paper saveAll(간격): Furnace 는 플레이어별 마지막 저장 시각을 내지 않아 간격과 상관없이 접속자를 모두 저장한다. */
    public void saveAll(int interval) { saveAll(); }

    /** Paper: 발전 과제·태그·레시피를 다시 읽어 접속자에게 보낸다(Bukkit updateResources 와 같은 길 — 전역 스레드에서 돈다). */
    public void reloadResources() { CraftServer.INSTANCE.updateResources(); }

    /** 바닐라 reloadTagData: 태그만 모두에게 다시 보낸다. */
    public void reloadTagData() { org.domi.furnace.compat.CompatInternals.get().broadcastTags(); }

    /**
     * 전용 서버의 loadAndSaveFiles 순서(밴·IP 밴·운영자·허용 목록). 읽기에서 입출력 오류가 난 목록은 쓰지 않는다.
     */
    public void loadAndSaveFiles() { org.domi.furnace.compat.nms.NmsStoredLists.loadAndSave((PlayerList) this); }

    /** 바닐라 removeAll: 접속자를 모두 서버 종료 문구로 내보낸다. */
    public void removeAll() { removeAll(false); }

    public void removeAll(boolean isRestarting) {
        for (ServerPlayer p : getPlayers()) {
            p.connection.disconnect(net.kyori.adventure.text.Component.translatable(
                    isRestarting ? "multiplayer.disconnect.restarting" : "multiplayer.disconnect.server_shutdown"), org.bukkit.event.player.PlayerKickEvent.Cause.UNKNOWN);
        }
    }

    /** Paper isWhiteListed: 허용 목록을 안 쓰거나, OP 이거나, 목록에 있으면 참. */
    public boolean isWhiteListed(com.mojang.authlib.GameProfile profile) {
        if (!CraftServer.INSTANCE.hasWhitelist()) return true;
        var p = CraftServer.INSTANCE.getOfflinePlayer(profile.getId());
        return p.isOp() || p.isWhitelisted();
    }

    /** Paper: 되살아날 자리를 찾고 PlayerRespawnEvent(그 까닭)를 부른 뒤 되살린다. */
    public ServerPlayer respawn(ServerPlayer player, boolean alive, org.bukkit.event.player.PlayerRespawnEvent.RespawnReason reason) {
        return respawn(player, null, alive, null, true, reason);
    }

    public ServerPlayer respawn(ServerPlayer player, net.minecraft.server.level.ServerLevel world, boolean alive, org.bukkit.Location location, boolean avoidSuffocation,
                                org.bukkit.event.player.PlayerRespawnEvent.RespawnReason reason) {
        return respawn(player, world, alive, location, avoidSuffocation, reason, new org.bukkit.event.player.PlayerRespawnEvent.RespawnFlag[0]);
    }

    /**
     * Paper: location 이 있으면 자리를 찾지도 이벤트를 부르지도 않고 그리로 보낸다(avoidSuffocation 이면 블록에 끼지 않을 때까지 위로 올린다). world 는 Paper 에서도
     * 갈 자리를 정하지 않는다. 바닐라는 새 ServerPlayer 를 만들어 돌려주지만 Furnace 는 접속 내내 같은 객체라 받은 것을 준다. 이벤트 처리기가 그
     * 플레이어를 끊었으면 바닐라처럼 null. region 틱 안에서 부르면 이 메서드가 돌아온 뒤 곧 끝난다. flags 는 서버가 정하는 값이라 이벤트에 더하지 않는다.
     */
    public ServerPlayer respawn(ServerPlayer player, net.minecraft.server.level.ServerLevel world, boolean alive, org.bukkit.Location location, boolean avoidSuffocation,
                                org.bukkit.event.player.PlayerRespawnEvent.RespawnReason reason, org.bukkit.event.player.PlayerRespawnEvent.RespawnFlag... flags) {
        if (location != null && avoidSuffocation) location = furnaceUnstuck(player, location);
        var why = reason == null ? org.domi.furnace.api.event.player.PlayerRespawnEvent.RespawnReason.PLUGIN
                : org.domi.furnace.api.event.player.PlayerRespawnEvent.RespawnReason.valueOf(reason.name());
        org.domi.furnace.compat.CompatInternals.get().lifecycle().respawn(player.getBukkitEntity().furnaceHandle(), alive, "DISCARDED", why,
                location == null ? null : org.domi.furnace.compat.paper.Compat.location(location));
        return location == null && player.hasDisconnected() ? null : player;
    }

    /** 바닐라: 플레이어 상자가 그 자리에서 무엇에 닿는 동안 한 칸씩 올린다(그 칸의 주인 스레드에서 본다). */
    private static org.bukkit.Location furnaceUnstuck(ServerPlayer player, org.bukkit.Location at) {
        var level = ((org.bukkit.craftbukkit.CraftWorld) at.getWorld()).getHandle();
        return org.domi.furnace.compat.nms.NmsOwner.call(level.getWorld().furnaceHandle(), at.getBlockX(), at.getBlockY(), at.getBlockZ(), "PlayerList#respawn", () -> {
            org.bukkit.Location to = at.clone();
            while (to.getY() < level.getMaxBuildHeight() && level.getWorld().hasCollisionsIn(
                    new org.bukkit.util.BoundingBox(to.getX() - 0.3, to.getY(), to.getZ() - 0.3, to.getX() + 0.3, to.getY() + 1.8, to.getZ() + 0.3))) to.add(0.0, 1.0, 0.0);
            return to;
        });
    }

    /** Paper: 보통 퇴장 문구("… 나갔습니다")로 아래를 부른다. */
    public net.kyori.adventure.text.Component remove(ServerPlayer player) { return furnaceRemove(player, null); }

    /**
     * Paper: 퇴장 통계·창 닫기 → PlayerQuitEvent(leaveMessage) → 저장 → 월드·목록·탭에서 빼고, 이벤트가 정한 퇴장 문구를 돌려준다(알리지는 않는다).
     * Paper 와의 차이: 접속도 끊는다 — 월드에 없는 플레이어의 접속을 남기면 다음 패킷에서 오류가 난다. 이미 나갔으면 null.
     */
    public net.kyori.adventure.text.Component remove(ServerPlayer player, net.kyori.adventure.text.Component leaveMessage) {
        return furnaceRemove(player, org.domi.furnace.compat.paper.AdventureBridge.textOrEmpty(leaveMessage));
    }

    private static net.kyori.adventure.text.Component furnaceRemove(ServerPlayer player, org.domi.furnace.api.text.Text message) {
        var left = org.domi.furnace.compat.CompatInternals.get().lifecycle().leave(player.getBukkitEntity().furnaceHandle(), message, null, false);
        return left == null ? null : org.domi.furnace.compat.paper.AdventureBridge.component(left);
    }

    /** 바닐라 getPlayerAdvancements: 그 플레이어의 발전 과제(같은 플레이어면 같은 객체). */
    public net.minecraft.server.PlayerAdvancements getPlayerAdvancements(ServerPlayer player) {
        return org.domi.furnace.compat.nms.NmsAdvancements.playerAdvancements(player);
    }

    /**
     * Paper: 같은 계정의 접속자를 내보낸 뒤(저장은 퇴장 처리가 한다) 오버월드에 {@code ServerPlayer} 를 만들고, 밴 → 허용 목록 → IP 밴 → 인원 검사 결과를 담아
     * {@code PlayerLoginEvent} 를 부른다. 거절이면 {@code listener.disconnect} 하고 null. 검사는 진짜 접속과 같은 서버 검사를 쓴다.
     */
    public ServerPlayer canPlayerLogin(net.minecraft.server.network.ServerLoginPacketListenerImpl listener, com.mojang.authlib.GameProfile profile) {
        UUID id = profile.getId();
        boolean sameName = io.papermc.paper.configuration.GlobalConfiguration.get().proxies.isProxyOnlineMode();
        List<ServerPlayer> duplicates = new ArrayList<>();
        for (ServerPlayer p : getPlayers()) {
            if (p.getUUID().equals(id) || sameName && p.getGameProfile().getName().equalsIgnoreCase(profile.getName())) duplicates.add(p);
        }
        for (ServerPlayer p : duplicates) {
            // Paper 의 save 는 따로 부르지 않는다 — Furnace 의 퇴장 처리가 저장하고, 여기서 부르면 다른 region 의 저장을 기다려야 한다
            p.connection.disconnect(Component.translatable("multiplayer.disconnect.duplicate_login"),
                    org.bukkit.event.player.PlayerKickEvent.Cause.DUPLICATE_LOGIN);
        }
        java.net.SocketAddress address = listener.connection.getRemoteAddress();
        MinecraftServer server = MinecraftServer.getServer();
        ServerPlayer player = new ServerPlayer(server, server.getLevel(net.minecraft.world.level.Level.OVERWORLD), profile);
        CraftPlayer bukkit = player.getBukkitEntity();
        var event = new org.bukkit.event.player.PlayerLoginEvent(bukkit, listener.connection.hostname,
                ((java.net.InetSocketAddress) address).getAddress(),
                ((java.net.InetSocketAddress) listener.connection.channel.remoteAddress()).getAddress());
        var refusal = org.domi.furnace.compat.CompatInternals.get().lifecycle().loginRefusal(id, profile.getName(), address);
        if (refusal != null) {
            event.disallow(org.bukkit.event.player.PlayerLoginEvent.Result.valueOf(refusal.result().name()), furnaceRefusalMessage(refusal.message()));
        }
        CraftServer.INSTANCE.getPluginManager().callEvent(event);
        if (event.getResult() != org.bukkit.event.player.PlayerLoginEvent.Result.ALLOWED) {
            listener.disconnect(io.papermc.paper.adventure.PaperAdventure.asVanilla(event.kickMessage()));
            return null;
        }
        return player;
    }

    /** Paper 는 허용 목록·가득 참 거절에 spigot.yml 문구를 쓴다. 플러그인이 바꾼 문구(ProfileWhitelistVerifyEvent)는 그대로 둔다. */
    private static net.kyori.adventure.text.Component furnaceRefusalMessage(org.domi.furnace.api.text.Text message) {
        var component = org.domi.furnace.compat.paper.AdventureBridge.component(message);
        if (component instanceof net.kyori.adventure.text.TranslatableComponent t) {
            var legacy = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection();
            if (t.key().equals("multiplayer.disconnect.not_whitelisted")) return legacy.deserialize(org.spigotmc.SpigotConfig.whitelistMessage);
            if (t.key().equals("multiplayer.disconnect.server_full")) return legacy.deserialize(org.spigotmc.SpigotConfig.serverFullMessage);
        }
        return component;
    }

    /** Paper placeNewPlayer 의 끝: 인벤토리 창을 잇고 접속 기록 한 줄을 남긴다(Paper 의 충돌 팀 설정은 Furnace 에 없다). */
    public void onPlayerJoinFinish(ServerPlayer player, net.minecraft.server.level.ServerLevel level, String address) {
        player.initInventoryMenu();
        org.slf4j.LoggerFactory.getLogger(net.minecraft.server.players.PlayerList.class).info("{}[{}] logged in with entity id {} at ([{}]{}, {}, {})",
                player.getName().getString(), address, player.getId(), level.getWorld().getName(), player.getX(), player.getY(), player.getZ());
    }
}
