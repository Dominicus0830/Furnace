package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.player.PlayerChannelEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.event.player.PlayerUnregisterChannelEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.ChannelNameTooLongException;
import org.bukkit.plugin.messaging.ChannelNotRegisteredException;
import org.bukkit.plugin.messaging.MessageTooLargeException;
import org.bukkit.plugin.messaging.Messenger;
import org.bukkit.plugin.messaging.PluginMessageListener;
import org.bukkit.plugin.messaging.PluginMessageListenerRegistration;
import org.bukkit.plugin.messaging.ReservedChannelException;
import org.bukkit.plugin.messaging.StandardMessenger;
import org.domi.furnace.api.packet.clientbound.ClientboundCustomPayloadPacket;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.MessagingPlugin;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** H4 묶음 E: Bukkit 플러그인 메시징(Messenger·PluginMessageListener·sendPluginMessage·BungeeCord 채널·채널 등록 이벤트). */
class PluginMessagingTest {

    @TempDir Path tmp;

    @BeforeEach
    void reset() {
        MessagingPlugin.REGISTERED.clear();
        RecorderPlugin.reset();
    }

    private Path messagingJar() throws Exception {
        return Jars.bukkit(tmp.resolve("messaging.jar"), "plugin.yml", """
                name: Messaging
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.MessagingPlugin
                api-version: '1.20'
                """, MessagingPlugin.class);
    }

    private Path recorderJar() throws Exception {
        return Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.20'
                """, java.util.Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
    }

    private static JavaPlugin plugin(FurnaceTestServer server, String name) {
        return ((BukkitPluginAdapter) server.plugin(name)).javaPlugin();
    }

    private static List<String> channelsIn(TestPlayer tp, String which) {
        List<String> out = new ArrayList<>();
        for (ClientboundCustomPayloadPacket m : tp.pluginMessages()) {
            if (!m.channel().equals(which)) continue;
            out.addAll(Arrays.asList(new String(m.data(), StandardCharsets.UTF_8).split("\0")));
        }
        return out;
    }

    private static List<ClientboundCustomPayloadPacket> on(TestPlayer tp, String channel) {
        return tp.pluginMessages().stream().filter(m -> m.channel().equals(channel)).toList();
    }

    private record Got(String channel, String player, byte[] data, boolean primary, String thread) {}

    // ------------------------------------------------------------------ 이름 검사(서버 없이)

    @Test
    void channelNamesAreValidatedAndBungeeCordIsTranslatedBothWays() {
        assertEquals("bungeecord:main", StandardMessenger.validateAndCorrectChannel("BungeeCord"));
        assertEquals("BungeeCord", StandardMessenger.validateAndCorrectChannel("bungeecord:main"));
        assertEquals("my:chan", StandardMessenger.validateAndCorrectChannel("my:chan"));
        assertThrows(IllegalArgumentException.class, () -> StandardMessenger.validateAndCorrectChannel("nocolon"));
        assertThrows(IllegalArgumentException.class, () -> StandardMessenger.validateAndCorrectChannel("My:Chan"));
        // Paper: 길이 한도는 paper.maxCustomChannelName(기본 Short.MAX_VALUE) — Spigot 의 64 가 아니다
        assertEquals(Short.MAX_VALUE, Messenger.MAX_CHANNEL_SIZE);
        String seventy = "mod:" + "x".repeat(70);
        assertEquals(seventy, StandardMessenger.validateAndCorrectChannel(seventy));
        assertThrows(ChannelNameTooLongException.class, () -> StandardMessenger.validateAndCorrectChannel("a:" + "b".repeat(Short.MAX_VALUE)));
        assertEquals(1048576, Messenger.MAX_MESSAGE_SIZE);
        // Paper: minecraft:register·minecraft:unregister 만 예약(Spigot 은 "minecraft" 를 담으면 모두)
        StandardMessenger m = new StandardMessenger();
        assertTrue(m.isReservedChannel("minecraft:register"));
        assertTrue(m.isReservedChannel("minecraft:unregister"));
        assertFalse(m.isReservedChannel("minecraft:custom"));
        assertFalse(m.isReservedChannel("myminecraft:x"));
        assertFalse(m.isReservedChannel("minecraft:brand"));
        assertFalse(m.isReservedChannel("BungeeCord"));
    }

    // ------------------------------------------------------------------ 서버

    @Test
    void outgoingNeedsRegistrationAndOnlyReachesClientsListeningOnTheChannel() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(messagingJar()).start()) {
            JavaPlugin pl = plugin(server, "Messaging");
            Messenger messenger = Bukkit.getMessenger();
            assertSame(messenger, Bukkit.getServer().getMessenger());
            TestPlayer tp = server.join("Dana");
            Player dana = Bukkit.getPlayerExact("Dana");
            byte[] hello = "hi".getBytes(StandardCharsets.UTF_8);

            assertThrows(ChannelNotRegisteredException.class, () -> dana.sendPluginMessage(pl, "test:out", hello));
            assertThrows(ReservedChannelException.class, () -> messenger.registerOutgoingPluginChannel(pl, "minecraft:register"));
            messenger.registerOutgoingPluginChannel(pl, "minecraft:custom");   // Paper 는 예약으로 보지 않는다
            messenger.registerOutgoingPluginChannel(pl, "test:out");
            assertTrue(messenger.isOutgoingChannelRegistered(pl, "test:out"));
            assertEquals(Set.of("minecraft:custom", "test:out"), messenger.getOutgoingChannels(pl));
            assertThrows(MessageTooLargeException.class, () -> dana.sendPluginMessage(pl, "test:out", new byte[Messenger.MAX_MESSAGE_SIZE + 1]));

            // 클라이언트가 알리지 않은 채널로는 보내지 않는다(CraftPlayer 와 같다)
            dana.sendPluginMessage(pl, "test:out", hello);
            tp.sync();
            assertTrue(on(tp, "test:out").isEmpty(), "알리지 않은 채널로 보냈다");

            tp.registerChannels("test:out");
            assertEquals(Set.of("test:out"), dana.getListeningPluginChannels());
            dana.sendPluginMessage(pl, "test:out", hello);
            Bukkit.getServer().sendPluginMessage(pl, "test:out", "all".getBytes(StandardCharsets.UTF_8));
            tp.sync();
            List<ClientboundCustomPayloadPacket> got = on(tp, "test:out");
            assertEquals(2, got.size(), String.valueOf(tp.pluginMessages()));
            assertArrayEquals(hello, got.get(0).data());
            assertEquals("all", new String(got.get(1).data(), StandardCharsets.UTF_8));
            assertEquals(Set.of("test:out"), Bukkit.getServer().getListeningPluginChannels());

            messenger.unregisterOutgoingPluginChannel(pl, "test:out");
            assertThrows(ChannelNotRegisteredException.class, () -> dana.sendPluginMessage(pl, "test:out", hello));
        }
    }

    @Test
    void incomingMessagesRunOnThePrimaryThreadAndRegistrationIsAnnounced() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(messagingJar()).start()) {
            JavaPlugin pl = plugin(server, "Messaging");
            Messenger messenger = Bukkit.getMessenger();
            TestPlayer early = server.join("Early");
            List<Got> got = new CopyOnWriteArrayList<>();
            PluginMessageListener listener = (channel, player, message) ->
                    got.add(new Got(channel, player.getName(), message, Bukkit.isPrimaryThread(), Thread.currentThread().getName()));
            PluginMessageListenerRegistration reg = messenger.registerIncomingPluginChannel(pl, "test:in", listener);
            assertTrue(reg.isValid());
            assertEquals("test:in", reg.getChannel());
            assertSame(pl, reg.getPlugin());
            assertThrows(IllegalArgumentException.class, () -> messenger.registerIncomingPluginChannel(pl, "test:in", listener), "같은 등록 두 번");
            assertEquals(Set.of("test:in"), messenger.getIncomingChannels());
            assertTrue(messenger.isIncomingChannelRegistered(pl, "test:in"));
            assertEquals(Set.of("test:in"), server.api().pluginChannels(), "Furnace 쪽 채널 등록");

            // 이미 들어온 사람에게도, 새로 들어오는 사람에게도 minecraft:register 로 알린다
            early.sync();
            assertTrue(channelsIn(early, "minecraft:register").contains("test:in"), String.valueOf(early.pluginMessages()));
            TestPlayer late = server.join("Late");
            late.sync();
            assertTrue(channelsIn(late, "minecraft:register").contains("test:in"));

            late.sendPluginMessage("test:in", new byte[]{1, 2, 3});
            late.sendPluginMessage("test:other", new byte[]{9});   // 등록 없는 채널은 아무도 받지 않는다
            assertEquals(1, got.size(), String.valueOf(got));
            Got g = got.get(0);
            assertEquals("test:in", g.channel());
            assertEquals("Late", g.player());
            assertArrayEquals(new byte[]{1, 2, 3}, g.data());
            assertTrue(g.primary(), "리스너는 주 스레드(전역)에서 돈다: " + g.thread());

            // 리스너 예외는 로그만 남고 다음 리스너는 계속 받는다
            List<String> second = new CopyOnWriteArrayList<>();
            PluginMessageListener boom = (c, p, m) -> { throw new IllegalStateException("boom"); };
            messenger.registerIncomingPluginChannel(pl, "test:in", boom);
            messenger.registerIncomingPluginChannel(pl, "test:in", (c, p, m) -> second.add(c));
            late.sendPluginMessage("test:in", new byte[]{4});
            assertEquals(2, got.size());
            assertEquals(List.of("test:in"), second);

            // 리스너를 모두 빼면 클라이언트에 minecraft:unregister
            early.clearPluginMessages();
            messenger.unregisterIncomingPluginChannel(pl, "test:in", listener);
            assertFalse(reg.isValid());
            assertEquals(Set.of("test:in"), server.api().pluginChannels(), "아직 리스너가 남았다");
            messenger.unregisterIncomingPluginChannel(pl, "test:in");
            assertTrue(messenger.getIncomingChannels().isEmpty());
            assertTrue(server.api().pluginChannels().isEmpty());
            early.sync();
            assertEquals(List.of("test:in"), channelsIn(early, "minecraft:unregister"));
            late.sendPluginMessage("test:in", new byte[]{5});
            assertEquals(2, got.size(), "등록을 푼 뒤에는 받지 않는다");
        }
    }

    @Test
    void bungeeCordChannelUsesTheLegacyNameOnTheBukkitSide() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(messagingJar()).start()) {
            JavaPlugin pl = plugin(server, "Messaging");
            Messenger messenger = Bukkit.getMessenger();
            // 프록시(BungeeCord·Velocity)는 들어오면서 bungeecord:main 을 알린다
            TestPlayer tp = server.join("Proxied", "bungeecord:main");
            tp.sync();   // 1.20.1 에는 구성 단계가 없다 — register 는 접속 뒤 플레이 패킷으로 온다
            Player p = Bukkit.getPlayerExact("Proxied");
            assertEquals(Set.of("BungeeCord"), p.getListeningPluginChannels());

            messenger.registerOutgoingPluginChannel(pl, "BungeeCord");
            assertEquals(Set.of("bungeecord:main"), messenger.getOutgoingChannels(pl));
            assertTrue(messenger.isOutgoingChannelRegistered(pl, "BungeeCord"));
            List<String> got = new CopyOnWriteArrayList<>();
            messenger.registerIncomingPluginChannel(pl, "BungeeCord", (c, who, m) -> got.add(c + " " + new String(m, StandardCharsets.UTF_8)));
            assertEquals(Set.of("bungeecord:main"), messenger.getIncomingChannels());
            assertEquals(Set.of("bungeecord:main"), server.api().pluginChannels());

            byte[] connect = "Connect".getBytes(StandardCharsets.UTF_8);
            p.sendPluginMessage(pl, "BungeeCord", connect);
            tp.sync();
            List<ClientboundCustomPayloadPacket> out = on(tp, "bungeecord:main");
            assertEquals(1, out.size(), String.valueOf(tp.pluginMessages()));
            assertArrayEquals(connect, out.get(0).data());

            tp.sendPluginMessage("bungeecord:main", "PlayerCount".getBytes(StandardCharsets.UTF_8));
            assertEquals(List.of("BungeeCord PlayerCount"), got, "리스너는 옛 이름 BungeeCord 로 받는다");
        }
    }

    /** 검토(PR #146) 재현 C: 64자 넘는 채널도 Paper 처럼 등록·알림 이벤트·전달이 된다. */
    @Test
    void channelsLongerThanSpigotsLimitWorkLikePaper() throws Exception {
        String longName = "mod:" + "x".repeat(70);
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(messagingJar()).start()) {
            JavaPlugin pl = plugin(server, "Messaging");
            List<String> got = new CopyOnWriteArrayList<>();
            Bukkit.getMessenger().registerIncomingPluginChannel(pl, longName, (c, p, d) -> got.add(c));
            TestPlayer tp = server.join("Long");
            tp.registerChannels(longName);
            tp.sendPluginMessage(longName, new byte[]{1});
            Player p = Bukkit.getPlayerExact("Long");
            assertTrue(p.getListeningPluginChannels().contains(longName));
            assertEquals(List.of("Long " + longName), MessagingPlugin.REGISTERED);
            assertEquals(List.of(longName), got);
        }
    }

    /** 검토(PR #146) 재현 D: 등록 동등성은 equals 로 본다 — equals 를 덮은 리스너는 다른 인스턴스로도 풀린다(Bukkit 과 같다). */
    @Test
    void registrationEqualityUsesEquals() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(messagingJar()).start()) {
            JavaPlugin pl = plugin(server, "Messaging");
            Messenger m = Bukkit.getMessenger();
            m.registerIncomingPluginChannel(pl, "test:eq", new EqListener());
            assertThrows(IllegalArgumentException.class, () -> m.registerIncomingPluginChannel(pl, "test:eq", new EqListener()), "equals 로 같은 등록");
            m.unregisterIncomingPluginChannel(pl, "test:eq", new EqListener());
            assertFalse(m.isIncomingChannelRegistered(pl, "test:eq"));
            assertTrue(server.api().pluginChannels().isEmpty());
        }
    }

    static final class EqListener implements PluginMessageListener {
        @Override public void onPluginMessageReceived(String channel, Player player, byte[] message) {}

        @Override public boolean equals(Object o) { return o instanceof EqListener; }

        @Override public int hashCode() { return 1; }
    }

    @Test
    void disablingThePluginDropsItsRegistrations() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(messagingJar()).start()) {
            JavaPlugin pl = plugin(server, "Messaging");
            Messenger messenger = Bukkit.getMessenger();
            messenger.registerOutgoingPluginChannel(pl, "test:out");
            messenger.registerIncomingPluginChannel(pl, "test:in", (c, p, m) -> {});
            TestPlayer tp = server.join("Dana");
            server.api().plugins().disable(server.plugin("Messaging"));
            assertFalse(pl.isEnabled());
            assertTrue(messenger.getIncomingChannels().isEmpty());
            assertTrue(messenger.getOutgoingChannels().isEmpty());
            assertTrue(server.api().pluginChannels().isEmpty());
            tp.sync();
            assertTrue(channelsIn(tp, "minecraft:unregister").contains("test:in"));
            Player dana = Bukkit.getPlayerExact("Dana");
            assertThrows(IllegalArgumentException.class, () -> dana.sendPluginMessage(pl, "test:out", new byte[0]), "꺼진 플러그인은 보낼 수 없다");
        }
    }

    @Test
    void clientChannelRegistrationFiresBukkitChannelEvents() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(messagingJar()).pluginJar(recorderJar()).start()) {
            // 1.20.1 에는 구성 단계가 없다 — 채널 알림은 플레이 패킷이라 접속 알림(PlayerJoinEvent) 뒤에 온다
            TestPlayer tp = server.join("Modded", "mod:a", "bungeecord:main");
            tp.registerChannels("mod:b", "mod:a");   // mod:a 는 이미 있다 — 다시 오지 않는다
            tp.unregisterChannels("mod:a", "mod:zzz");   // 없는 채널은 이벤트가 없다
            List<String> order = new ArrayList<>();
            for (Event e : RecorderPlugin.SEEN) {
                if (e instanceof PlayerJoinEvent) order.add("join");
                else if (e instanceof PlayerRegisterChannelEvent r) order.add("+" + r.getChannel());
                else if (e instanceof PlayerUnregisterChannelEvent u) order.add("-" + u.getChannel());
                else if (e instanceof PlayerChannelEvent) order.add("?");
            }
            assertEquals(List.of("join", "+mod:a", "+BungeeCord", "+mod:b", "-mod:a"), order);
            // PlayerRegisterChannelEvent 만 받는 처리기에는 거둔 이벤트가 오지 않는다
            assertEquals(List.of("Modded mod:a", "Modded BungeeCord", "Modded mod:b"), MessagingPlugin.REGISTERED);
            assertEquals(Set.of("BungeeCord", "mod:b"), Bukkit.getPlayerExact("Modded").getListeningPluginChannels());

            // CraftPlayer.addChannel·removeChannel: 클라이언트가 알리지 않은 채널을 플러그인이 넣는다(ViaVersion 이 반사로 부른다)
            RecorderPlugin.SEEN.clear();
            Player modded = Bukkit.getPlayerExact("Modded");
            modded.getClass().getMethod("addChannel", String.class).invoke(modded, "vv:test");
            modded.getClass().getMethod("addChannel", String.class).invoke(modded, "vv:test");
            assertEquals(Set.of("BungeeCord", "mod:b", "vv:test"), modded.getListeningPluginChannels());
            modded.getClass().getMethod("removeChannel", String.class).invoke(modded, "vv:test");
            assertEquals(Set.of("BungeeCord", "mod:b"), modded.getListeningPluginChannels());
            assertEquals(List.of("PlayerRegisterChannelEvent vv:test", "PlayerUnregisterChannelEvent vv:test"), RecorderPlugin.SEEN.stream()
                    .filter(PlayerChannelEvent.class::isInstance).map(e -> e.getClass().getSimpleName() + " " + ((PlayerChannelEvent) e).getChannel()).toList());
            for (int i = modded.getListeningPluginChannels().size(); i < 128; i++) modded.getClass().getMethod("addChannel", String.class).invoke(modded, "vv:c" + i);
            var tooMany = assertThrows(java.lang.reflect.InvocationTargetException.class, () -> modded.getClass().getMethod("addChannel", String.class).invoke(modded, "vv:more"));
            assertEquals(IllegalStateException.class, tooMany.getCause().getClass());
        }
    }
}
