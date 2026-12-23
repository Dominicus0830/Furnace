package org.domi.furnace.compat.shimgen.o3;

import com.mojang.authlib.GameProfile;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.domi.furnace.test.FurnaceTestServer;

/** 접속 검사·접속 끝 — shim 쪽. {@link ShimLoginShellTest} 가 전체 껍데기 로더에 올려 부른다. */
public final class ShimLoginProbe {
    private ShimLoginProbe() {}

    private static final List<String> LOG = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static volatile boolean allowAll;

    private static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    private static GameProfile profile(String name) {
        return new GameProfile(UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)), name);
    }

    /** 플러그인이 만드는 것과 같은 가짜 접속: 보내기·끊기를 받아 적고 주소를 정해 둔다. */
    private static ServerLoginPacketListenerImpl listener() throws ReflectiveOperationException {
        var address = new InetSocketAddress("127.0.0.1", 40000);
        var connection = new Connection((net.minecraft.network.PacketListener) null) {
            @Override public void send(Packet<?> packet) {}
            @Override public void disconnect(Component reason) { LOG.add("disconnect " + reason.getString()); }
        };
        connection.channel = new io.netty.channel.embedded.EmbeddedChannel() {
            @Override public java.net.SocketAddress remoteAddress() { return address; }
        };
        connection.address = address;
        connection.hostname = "play.example.test:25565";
        // 얇은 컴파일 세계에는 이 생성자가 없다 — 전체 껍데기의 Paper 생성자를 플러그인처럼 부른다
        return ServerLoginPacketListenerImpl.class.getConstructor(MinecraftServer.class, Connection.class, boolean.class)
                .newInstance(MinecraftServer.getServer(), connection, false);
    }

    private static String login(net.minecraft.server.players.PlayerList list, GameProfile profile) {
        ServerPlayer p;
        try {
            p = list.canPlayerLogin(listener(), profile);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return p == null ? "denied" : "allowed " + p.getGameProfile().getName() + " online=" + p.getBukkitEntity().isOnline();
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
            Bukkit.getPluginManager().registerEvent(PlayerLoginEvent.class, listener, org.bukkit.event.EventPriority.NORMAL, (l, e) -> {
                var ev = (PlayerLoginEvent) e;
                LOG.add("login " + ev.getPlayer().getName() + " " + ev.getResult() + " " + ev.getHostname() + " "
                        + PlainTextComponentSerializer.plainText().serialize(ev.kickMessage()));
                if (allowAll) ev.allow();
            }, order);
            Bukkit.getPluginManager().registerEvent(PlayerKickEvent.class, listener, org.bukkit.event.EventPriority.NORMAL, (l, e) -> {
                var ev = (PlayerKickEvent) e;
                LOG.add("kick " + ev.getPlayer().getName() + " " + ev.getCause());
            }, order);
            var list = server.onGlobal(() -> ((CraftServer) Bukkit.getServer()).getHandle());
            String host = " play.example.test:25565 ";

            LOG.clear();
            check(out, "allowed", "allowed Fresh online=false", server.onGlobal(() -> login(list, profile("Fresh"))));
            check(out, "allowed event", List.of("login Fresh ALLOWED" + host), List.copyOf(LOG));

            LOG.clear();
            server.onGlobal(() -> {
                var banned = profile("Banned");
                org.bukkit.ban.ProfileBanList bans = Bukkit.getBanList(BanList.Type.PROFILE);
                bans.addBan(Bukkit.createProfile(banned.getId(), banned.getName()), "no entry", (java.util.Date) null, "test");
                return null;
            });
            check(out, "banned", "denied", server.onGlobal(() -> login(list, profile("Banned"))));
            check(out, "banned event, then disconnect", List.of("login Banned KICK_BANNED" + host, "disconnect"),
                    LOG.stream().map(s -> s.startsWith("login") ? s.substring(0, s.indexOf(host) + host.length()) : s.split(" ")[0]).toList());

            LOG.clear();
            server.onGlobal(() -> { Bukkit.setWhitelist(true); return null; });
            check(out, "not on the whitelist", "denied", server.onGlobal(() -> login(list, profile("Stranger"))));
            String white = org.spigotmc.SpigotConfig.whitelistMessage;
            check(out, "whitelist event", List.of("login Stranger KICK_WHITELIST" + host + white, "disconnect " + white), List.copyOf(LOG));
            allowAll = true;
            check(out, "a plugin can let them in", "allowed Stranger online=false", server.onGlobal(() -> login(list, profile("Stranger"))));
            allowAll = false;
            server.onGlobal(() -> { Bukkit.setWhitelist(false); return null; });

            LOG.clear();
            // 시험 서버에는 네트워크가 없어 setMaxPlayers 가 안 된다 — 서버가 읽는 설정 값을 바꾼다
            var props = server.internals().settings().get();
            var maxField = props.getClass().getField("maxPlayers");
            maxField.setAccessible(true);
            int max = maxField.getInt(props);
            maxField.setInt(props, 0);
            check(out, "full", "denied", server.onGlobal(() -> login(list, profile("Late"))));
            String full = org.spigotmc.SpigotConfig.serverFullMessage;
            check(out, "full event", List.of("login Late KICK_FULL" + host + full, "disconnect " + full), List.copyOf(LOG));
            maxField.setInt(props, max);

            var a = server.join("Twice");
            server.awaitPlayersTicking();
            LOG.clear();
            var same = new GameProfile(a.uuid(), "Twice");
            check(out, "same account again", "allowed Twice online=false", server.onGlobal(() -> login(list, same)));
            server.tickUntil(() -> Bukkit.getPlayer(a.uuid()) == null, "old connection left");
            check(out, "old one is kicked before the login event", "kick Twice DUPLICATE_LOGIN", LOG.isEmpty() ? "" : LOG.get(0));

            var b = server.join("Done");
            server.awaitPlayersTicking();
            server.onGlobal(() -> {
                var sp = list.getPlayer(b.uuid());
                list.onPlayerJoinFinish(sp, (net.minecraft.server.level.ServerLevel) sp.level(), "local");
                return null;
            });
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
