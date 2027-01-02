package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.channel.Channel;
import io.netty.channel.EventLoop;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.function.Function;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.packet.GenericPacket;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.packet.clientbound.ClientboundSetTimePacket;
import org.domi.furnace.api.packet.clientbound.ClientboundSystemChatPacket;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * ProtocolLib 다리 2b-2: Furnace 서버가 스스로 보내는 패킷이 연결의 가로채기 자리({@code channel.eventLoop().execute(작업)})를 지나
 * 패킷 라이브러리가 보고·바꾸고·취소한다. 진짜 ProtocolLib 은 저장소 시험에 넣지 않았다 — 리스너 목록과 채널 프록시를 흉내 낸다(VirtualChannelTest 와 같은 방법).
 */
class ProtocolLibBridgeTest {

    @TempDir
    Path tmp;

    private FurnaceTestServer start() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("plb.jar"), "name: Plb\nversion: '1'\nmain: plb.P\napi-version: '1.21'\n",
                Map.of("plb.P", "package plb; public final class P extends org.bukkit.plugin.java.JavaPlugin {}"), Set.of());
        return FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
    }

    private static Connection connectionOf(String name) {
        return ((CraftPlayer) Bukkit.getPlayer(name)).getHandle().connection.compatConnection();
    }

    private static Field packetField(Object action) {
        for (Field f : action.getClass().getDeclaredFields()) {
            if (Packet.class.isAssignableFrom(f.getType())) {
                f.setAccessible(true);
                return f;
            }
        }
        throw new AssertionError("작업에 Packet 형식 필드가 없다: " + action.getClass());
    }

    /** 본 것 하나: 작업 안의 패킷, 그때 주 스레드였나. */
    record Seen(Object packet, boolean primary) {}

    /**
     * 패킷 라이브러리처럼 channel 필드를 이벤트 루프만 바꾼 프록시로 갈아 끼운다. hook 은 작업 안의 패킷을 받아 바꿀 패킷(같은 것이면 그대로)이나
     * null(취소)을 돌려준다.
     */
    private static List<Seen> install(Connection c, Function<Object, Object> hook) throws Exception {
        Channel real = c.channel;
        EventLoop realLoop = real.eventLoop();
        List<Seen> seen = new CopyOnWriteArrayList<>();
        EventLoop loop = (EventLoop) Proxy.newProxyInstance(EventLoop.class.getClassLoader(), new Class<?>[] {EventLoop.class}, (p, m, a) -> {
            if (m.getName().equals("execute")) {
                Runnable r = (Runnable) a[0];
                Field f = packetField(r);
                Object packet = f.get(r);
                seen.add(new Seen(packet, Bukkit.isPrimaryThread()));
                Object out = hook.apply(packet);
                if (out == null) return null;
                if (out != packet) f.set(r, out);
                realLoop.execute(r);
                return null;
            }
            return m.invoke(realLoop, a);
        });
        Channel proxy = (Channel) Proxy.newProxyInstance(Channel.class.getClassLoader(), new Class<?>[] {Channel.class}, (p, m, a) ->
                m.getName().equals("eventLoop") ? loop : m.invoke(real, a));
        Field ch = Connection.class.getDeclaredField("channel");
        ch.setAccessible(true);
        ch.set(c, proxy);
        return seen;
    }

    private static BukkitPluginAdapter owner() {
        BukkitPluginAdapter a = CompatPluginManager.adapterOrNull(Bukkit.getPluginManager().getPlugin("Plb"));
        assertNotNull(a);
        return a;
    }

    /** 라이브러리와 다른 플러그인의 netty 처리기가 한 접속에 함께 있으면(TAB + ProtocolLib) 둘 다 한 번씩 보고, 처리기는 라이브러리가 바꾼 것을 본다. */
    @Test
    void libraryAndPlainPipelineHandlerBothSeeEachPacketOnce() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Both");
            server.tick(2);
            tp.sync();
            Set<Class<?>> listened = new CopyOnWriteArraySet<>(List.of(net.minecraft.network.protocol.game.ClientboundSetTimePacket.class));
            ProtocolLibBridge bridge = ProtocolLibBridge.start(owner(), () -> (Collection<Class<?>>) (Collection<?>) listened);
            try {
                bridge.resync();
                Connection c = connectionOf("Both");
                List<Seen> library = install(c, packet -> packet instanceof net.minecraft.network.protocol.game.ClientboundSetTimePacket t && t.gameTime() == 1L
                        ? new net.minecraft.network.protocol.game.ClientboundSetTimePacket(2L, 2L, true) : packet);
                List<Seen> handler = new CopyOnWriteArrayList<>();
                c.channel.pipeline().addBefore("packet_handler", "plain", new io.netty.channel.ChannelDuplexHandler() {
                    @Override
                    public void write(io.netty.channel.ChannelHandlerContext ctx, Object msg, io.netty.channel.ChannelPromise promise) throws Exception {
                        handler.add(new Seen(msg, Bukkit.isPrimaryThread()));
                        super.write(ctx, msg, promise);
                    }
                });
                assertTrue(c.compatHandlersSeeOutbound());
                tp.clearReceived();
                Furnace.server().packets().send(tp.player(), new ClientboundSetTimePacket(1L, 2L));                                     // 서버가 보낸 것
                c.send(new net.minecraft.network.protocol.game.ClientboundSetTimePacket(42L, 43L, true));   // 플러그인이 보낸 것
                tp.awaitPacket(PacketTypes.Clientbound.SET_TIME, t -> t.gameTime() == 42L);
                assertEquals(List.of(1L, 42L), times(library).stream().sorted().toList(), "한 번씩 본다(플러그인이 보낸 것은 부른 스레드에서 먼저 볼 수 있다)");
                assertEquals(List.of(2L, 42L), times(handler));
                assertTrue(handler.stream().noneMatch(Seen::primary), "처리기는 네트워크 스레드로 돈다");
                assertEquals(List.of(2L, 42L), tp.received(PacketTypes.Clientbound.SET_TIME).stream().map(ClientboundSetTimePacket::gameTime)
                        .filter(t -> t == 1L || t == 2L || t == 42L).toList());

                // 처리기를 빼면 라이브러리는 다시 자기 다리로 본다
                c.channel.pipeline().remove("plain");
                library.clear();
                Furnace.server().packets().send(tp.player(), new ClientboundSetTimePacket(1L, 2L));
                tp.awaitPacket(PacketTypes.Clientbound.SET_TIME, t -> t.gameTime() == 2L);
                assertEquals(List.of(1L), times(library));
            } finally {
                bridge.stop();
            }
        }
    }

    /** 번들을 듣는 동안만 번들이 통째로 라이브러리를 지난다. 다른 패킷은 그때도 듣는 종류만 보인다. */
    @Test
    void bundlesAreSeenWholeWhileTheyAreListenedTo() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Bun");
            server.tick(2);
            tp.sync();
            Set<Class<?>> listened = new CopyOnWriteArraySet<>(List.of(net.minecraft.network.protocol.game.ClientboundBundlePacket.class));
            ProtocolLibBridge bridge = ProtocolLibBridge.start(owner(), () -> (Collection<Class<?>>) (Collection<?>) listened);
            try {
                Connection c = connectionOf("Bun");
                bridge.resync();
                assertTrue(c.compatHandlersSeeOutbound());
                List<Seen> seen = install(c, packet -> {
                    if (!(packet instanceof net.minecraft.network.protocol.game.ClientboundBundlePacket b)) return packet;
                    var kept = new java.util.ArrayList<Packet<? super net.minecraft.network.protocol.game.ClientGamePacketListener>>();
                    for (var p : b.subPackets()) if (((net.minecraft.network.protocol.game.ClientboundSetTimePacket) p).gameTime() != 2L) kept.add(p);
                    return new net.minecraft.network.protocol.game.ClientboundBundlePacket(kept);
                });
                tp.clearReceived();
                Furnace.server().packets().sendBundle(tp.player(), List.of(new ClientboundSetTimePacket(1L, 1L), new ClientboundSetTimePacket(2L, 2L)));
                Furnace.server().packets().send(tp.player(), new ClientboundSetTimePacket(42L, 42L));
                tp.awaitPacket(PacketTypes.Clientbound.SET_TIME, t -> t.gameTime() == 42L);
                assertEquals(List.of(1L, 42L), received(tp), "묶음에서 하나를 뺐다");
                assertEquals(1, seen.size(), "묶음 하나만 — 듣지 않는 종류는 보이지 않는다: " + seen);
                assertTrue(seen.getFirst().primary());

                listened.clear();
                bridge.resync();
                assertFalse(c.compatHandlersSeeOutbound(), "듣는 것이 없으면 걸개도 없다");
                Furnace.server().packets().sendBundle(tp.player(), List.of(new ClientboundSetTimePacket(1L, 1L), new ClientboundSetTimePacket(2L, 2L)));
                tp.awaitPacket(PacketTypes.Clientbound.SET_TIME, t -> t.gameTime() == 2L);
                assertEquals(1, seen.size());
            } finally {
                bridge.stop();
            }
        }
    }

    private static List<Long> received(TestPlayer tp) {
        return tp.received(PacketTypes.Clientbound.SET_TIME).stream().map(ClientboundSetTimePacket::gameTime).filter(t -> t == 1L || t == 2L || t == 42L).toList();
    }

    private static List<Long> times(List<Seen> seen) {
        return seen.stream().filter(s -> s.packet() instanceof net.minecraft.network.protocol.game.ClientboundSetTimePacket)
                .map(s -> ((net.minecraft.network.protocol.game.ClientboundSetTimePacket) s.packet()).gameTime()).filter(t -> t == 1L || t == 2L || t == 42L).toList();
    }

    @Test
    void serverSentPacketsPassTheLibraryWhichCanChangeCancelOrReplaceThem() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Lib");
            server.tick(2);
            tp.sync();
            Set<Class<?>> listened = new CopyOnWriteArraySet<>(List.of(net.minecraft.network.protocol.game.ClientboundSetTimePacket.class,
                    net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class, net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket.class,
                    net.minecraft.network.protocol.game.ClientboundSetHealthPacket.class,
                    // 로그인 단계·번들은 Furnace 패킷 API 범위 밖 — 조용히 건너뛴다
                    net.minecraft.network.protocol.login.ClientboundLoginFinishedPacket.class));
            ProtocolLibBridge bridge = ProtocolLibBridge.start(owner(), () -> (Collection<Class<?>>) (Collection<?>) listened);
            try {
                bridge.resync();
                assertEquals(Set.of(PacketTypes.Clientbound.SET_TIME, PacketTypes.Clientbound.SYSTEM_CHAT, PacketTypes.Clientbound.SET_TITLE_TEXT,
                        PacketTypes.Clientbound.SET_HEALTH), bridge.types());

                Connection c = connectionOf("Lib");
                List<Seen> seen = install(c, packet -> {
                    // 시간은 바꾸고, "secret" 채팅은 취소하고, 제목은 다른 종류(채팅)로 바꾼다
                    if (packet instanceof net.minecraft.network.protocol.game.ClientboundSetTimePacket t && t.gameTime() == 1L) {
                        return new net.minecraft.network.protocol.game.ClientboundSetTimePacket(777L, 888L, true);
                    }
                    if (packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket s
                            && net.minecraft.network.chat.Component.furnace(s.content()).plainText().equals("secret")) {
                        return null;
                    }
                    if (packet instanceof net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket) {
                        return new net.minecraft.network.protocol.game.ClientboundSystemChatPacket(net.minecraft.network.chat.Component.literal("was title"), false);
                    }
                    return packet;
                });
                tp.clearReceived();
                var player = tp.player();
                // Furnace 패킷 API 로 보낸 것(플러그인 패킷)·서버 자신이 보내는 채팅 모두 라이브러리를 지난다
                Furnace.server().packets().send(player, new ClientboundSetTimePacket(1L, 2L));
                player.sendMessage(Text.text("secret"));
                player.sendMessage(Text.text("open"));
                player.sendPacket(new org.domi.furnace.api.packet.clientbound.ClientboundSetTitleTextPacket(Text.text("t")));
                Furnace.server().packets().send(player, new org.domi.furnace.api.packet.clientbound.ClientboundSetHealthPacket(5f, 11, 0.5f));
                tp.awaitPacket(PacketTypes.Clientbound.SET_HEALTH, g -> g.food() == 11);
                tp.flushReceived();

                assertEquals(List.of("ClientboundSetTimePacket[gameTime=777, dayTime=888, tickDayTime=true]"),
                        tp.received(PacketTypes.Clientbound.SET_TIME).stream().filter(t -> t.gameTime() != 0L && t.gameTime() == 777L || t.gameTime() == 1L)
                                .map(Object::toString).toList(), "라이브러리가 바꾼 시간이 나간다");
                List<String> chat = tp.received(PacketTypes.Clientbound.SYSTEM_CHAT).stream().map(m -> m.message().plainText()).toList();
                assertFalse(chat.contains("secret"), "라이브러리가 취소한 채팅은 나가지 않는다: " + chat);
                assertTrue(chat.contains("open"), chat.toString());
                assertTrue(chat.contains("was title"), "다른 종류로 바꾼 것은 그것이 나간다: " + chat);
                assertTrue(tp.received(PacketTypes.Clientbound.SET_TITLE_TEXT).isEmpty());
                assertEquals(5f, tp.received(PacketTypes.Clientbound.SET_HEALTH).getLast().health(), "손대지 않은 것은 그대로");
                assertTrue(seen.stream().allMatch(Seen::primary), "가로채는 동안은 주 스레드다(ProtocolLib 이 주 스레드 리스너 때문에 1틱 미루지 않게)");
                // 한 번씩만 본다: 바꾼 시간(라이브러리가 낸 것)이 다시 라이브러리를 지나지 않는다
                long times = seen.stream().filter(s -> s.packet() instanceof net.minecraft.network.protocol.game.ClientboundSetTimePacket t && t.gameTime() == 777L).count();
                assertEquals(0, times, "라이브러리가 바꾼 결과는 다시 보이지 않는다");
                long replaced = seen.stream().filter(s -> s.packet() instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket m
                        && net.minecraft.network.chat.Component.furnace(m.content()).plainText().equals("was title")).count();
                assertEquals(0, replaced, "다른 종류로 바꾼 결과도 다시 보이지 않는다");

                // 플러그인이 NMS 로 보낸 것(2b-1 경로)은 라이브러리가 한 번만 본다 — Furnace 쪽 다리가 또 보이지 않는다
                seen.clear();
                tp.clearReceived();
                ((CraftPlayer) Bukkit.getPlayer("Lib")).getHandle().connection.send(new net.minecraft.network.protocol.game.ClientboundSetTimePacket(42L, 43L, true));
                tp.awaitPacket(PacketTypes.Clientbound.SET_TIME, t -> t.gameTime() == 42L);
                assertEquals(1, seen.stream().filter(s -> s.packet() instanceof net.minecraft.network.protocol.game.ClientboundSetTimePacket t && t.gameTime() == 42L).count());

                // 라이브러리가 듣지 않게 되면(리스너 제거) 구독도 풀린다
                listened.clear();
                bridge.resync();
                assertEquals(Set.of(), bridge.types());
                seen.clear();
                Furnace.server().packets().send(player, new ClientboundSystemChatPacket(Text.text("plain"), false));
                tp.awaitPacket(PacketTypes.Clientbound.SYSTEM_CHAT, m -> m.message().plainText().equals("plain"));
                assertTrue(seen.isEmpty(), "듣지 않는 종류는 라이브러리를 지나지 않는다: " + seen);
            } finally {
                bridge.stop();
            }
            assertTrue(ProtocolLibBridge.active() == null);
        }
    }

    /** 시간·채팅만 받은 순서대로 — "t4242", "c:글". */
    private static List<String> order(TestPlayer tp) {
        List<String> out = new java.util.ArrayList<>();
        for (var p : tp.received()) {
            if (p instanceof ClientboundSetTimePacket t) out.add("t" + t.gameTime());
            else if (p instanceof ClientboundSystemChatPacket m) out.add("c:" + m.message().plainText());
        }
        return out;
    }

    /**
     * 검토 R2·R3: 리스너 안에서 같은 플레이어에게 보낸 것(ProtocolLib sendServerPacket·Bukkit sendMessage·Furnace 리스너의 send)은 가로챈 패킷
     * 앞에 나간다(Paper+ProtocolLib 과 같은 순서) — 묶음 안 패킷이면 그 묶음 앞. 다른 종류로 바꾼 것도 그 자리. R4: 다른 필드만 바꿔도 속도가 그대로.
     */
    @Test
    void sendsFromInsideListenersGoBeforeTheInterceptedPacket() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Nest");
            server.tick(2);
            tp.sync();
            var player = tp.player();
            // Furnace 자체 리스너(라이브러리 없음)도 같은 규칙
            var sub = Furnace.server().packets().listen(owner(), PacketTypes.Clientbound.SYSTEM_CHAT, e -> {
                if (e.packet().message().plainText().equals("own")) Furnace.server().packets().send(e.player(), new ClientboundSetTimePacket(4141L, 1L));
            });
            tp.clearReceived();
            player.sendMessage(Text.text("own"));
            tp.awaitPacket(PacketTypes.Clientbound.SET_TIME, t -> t.gameTime() == 4141L);
            assertEquals(List.of("t4141", "c:own"), order(tp).stream().filter(x -> !x.startsWith("t0") && !x.equals("t1")).toList());
            sub.unsubscribe();

            Set<Class<?>> listened = Set.of(net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class,
                    net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket.class);
            ProtocolLibBridge bridge = ProtocolLibBridge.start(owner(), () -> (Collection<Class<?>>) (Collection<?>) listened);
            try {
                bridge.resync();
                Connection c = connectionOf("Nest");
                List<Integer> motionSeen = new CopyOnWriteArrayList<>();
                install(c, packet -> {
                    if (packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket m) {
                        String text = net.minecraft.network.chat.Component.furnace(m.content()).plainText();
                        if (text.equals("nest") || text.equals("b2")) {   // ProtocolLib 리스너 안의 sendServerPacket·sendMessage
                            ((CraftPlayer) Bukkit.getPlayer("Nest")).getHandle().connection.send(new net.minecraft.network.protocol.game.ClientboundSetTimePacket(4242L, 1L, true));
                            Bukkit.getPlayer("Nest").sendMessage("echo-" + text);
                        }
                        if (text.equals("swap")) {
                            return new net.minecraft.network.protocol.game.ClientboundSetTimePacket(4343L, 1L, true);
                        }
                    }
                    if (packet instanceof net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket mo) {
                        motionSeen.add((int) Math.round(mo.getMovement().x * 8000.0));
                        // 다른 필드(엔티티 번호)만 바꾼다 — 속도는 본 값 그대로 나가야 한다
                        return new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(mo.getId() + 1, mo.getMovement());
                    }
                    return packet;
                });

                tp.clearReceived();
                player.sendMessage(Text.text("nest"));
                tp.awaitPacket(PacketTypes.Clientbound.SYSTEM_CHAT, m -> m.message().plainText().equals("nest"));
                assertEquals(List.of("t4242", "c:echo-nest", "c:nest"), order(tp), "리스너 안에서 보낸 것이 먼저");

                tp.clearReceived();
                player.sendMessage(Text.text("swap"));
                player.sendMessage(Text.text("after"));
                tp.awaitPacket(PacketTypes.Clientbound.SYSTEM_CHAT, m -> m.message().plainText().equals("after"));
                assertEquals(List.of("t4343", "c:after"), order(tp), "다른 종류로 바꾼 것은 그 자리에");

                tp.clearReceived();
                Furnace.server().packets().sendBundle(player, List.of(new ClientboundSystemChatPacket(Text.text("b1"), false),
                        new ClientboundSystemChatPacket(Text.text("b2"), false)));
                tp.awaitPacket(PacketTypes.Clientbound.SYSTEM_CHAT, m -> m.message().plainText().equals("b2"));
                // b2 에서 보낸 것이 묶음 첫 패킷 b1 보다 앞(시험 클라이언트는 구분자를 모으지 않는다)
                assertEquals(List.of("t4242", "c:echo-b2", "c:b1", "c:b2"), order(tp), "묶음 안에서 보낸 것은 묶음 앞");

                // R4: 리스너가 본 값과 나가는 값이 같아야 한다
                tp.clearReceived();
                Furnace.server().packets().send(player, new org.domi.furnace.api.packet.clientbound.ClientboundSetEntityMotionPacket(70, 16380 / 8000.0, -16380 / 8000.0, 0.0001));
                var got = tp.awaitPacket(PacketTypes.Clientbound.SET_ENTITY_MOTION, m -> m.entityId() == 71);
                assertEquals(List.of(16380), motionSeen);
                // 1.21.9 부터 속도는 15비트로 줄여 보낸다(LpVec3). 리스너를 거쳐도 한 번만 줄인 값과 같아야 한다
                var wire = io.netty.buffer.Unpooled.buffer();
                org.domi.furnace.server.net.io.LpVec3.write(wire, 16380 / 8000.0, -16380 / 8000.0, 0.0001);
                double[] once = org.domi.furnace.server.net.io.LpVec3.read(wire);
                wire.release();
                assertEquals(once[0], got.velocityX());
                assertEquals(once[1], got.velocityY());
                assertEquals(once[2], got.velocityZ());
            } finally {
                bridge.stop();
            }
        }
    }

    /** 검토 R1: 스폰 패킷 리스너 안에서 패킷의 엔티티 번호로 엔티티를 찾는다(ProtocolLib getEntityFromID → ServerLevel#getEntity). */
    @Test
    void spawnListenersCanLookUpTheNewEntity() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Trk");
            server.tick(2);
            tp.sync();
            ProtocolLibBridge bridge = ProtocolLibBridge.start(owner(), () -> List.of(net.minecraft.network.protocol.game.ClientboundAddEntityPacket.class,
                    net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket.class));
            try {
                bridge.resync();
                net.minecraft.server.level.ServerLevel level = ((org.bukkit.craftbukkit.CraftWorld) Bukkit.getPlayer("Trk").getWorld()).getHandle();
                List<String> found = new CopyOnWriteArrayList<>();
                install(connectionOf("Trk"), packet -> {
                    int id = packet instanceof net.minecraft.network.protocol.game.ClientboundAddEntityPacket a ? a.getId()
                            : packet instanceof net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket t ? t.id() : -1;
                    if (id >= 0) {
                        try {
                            net.minecraft.world.entity.Entity e = level.getEntity(id);
                            found.add(packet.getClass().getSimpleName() + ":" + (e == null ? "null" : e.getBukkitEntity().getType().name()));
                        } catch (RuntimeException ex) {
                            found.add(ex.getClass().getSimpleName());
                        }
                    }
                    return packet;
                });
                var loc = tp.player().location();
                // 돼지를 놓을 청크를 Trk 가 받은 뒤에 놓는다 — 아직 안 받았으면(부하에서 청크 보내기가 밀림) 바닐라처럼 추적하지 않아 틱을 더 돌기 전에는
                // add_entity 가 오지 않는다(부하 반복 80번 중 1번).
                var trk = server.internals().playerByName("Trk");
                var pigChunk = new org.domi.furnace.server.world.ChunkPos((int) Math.floor(loc.x()) >> 4, (int) Math.floor(loc.z() + 3) >> 4);
                for (int i = 0; i < 200 && !server.internals().world().chunkReady(pigChunk, trk); i++) server.tick();
                server.execute("summon minecraft:pig " + loc.x() + " " + loc.y() + " " + (loc.z() + 3));
                server.tick(3);
                tp.awaitPacket(PacketTypes.Clientbound.ADD_ENTITY, a -> a.entityType().equals("minecraft:pig"));
                // 전에는 서버가 스폰 묶음을 보낸 뒤에야 엔티티를 번호 색인에 넣어 가끔 "ClientboundAddEntityPacket:null" 이었다(T-160, ChunkLevel.addFreshEntity)
                assertEquals(List.of("ClientboundAddEntityPacket:PIG"), found, "막 생긴 엔티티도 찾는다(네트워크 스레드가 주 스레드로 표시된 채)");
                assertEquals(1, bridge.heldCount());

                // 검토 R1b: 한참 뒤(약참조 캐시가 GC 로 비어도) 같은 엔티티의 다른 패킷에서도 찾는다 — 월드에 있는 동안 붙잡는다
                found.clear();
                for (int i = 0; i < 3; i++) System.gc();
                bridge.resync();
                server.execute("tp @e[type=minecraft:pig,limit=1] " + (loc.x() + 20) + " " + loc.y() + " " + (loc.z() + 3));
                server.tick(3);
                tp.awaitPacket(PacketTypes.Clientbound.ENTITY_POSITION_SYNC, t -> true);
                assertEquals(List.of("ClientboundEntityPositionSyncPacket:PIG"), found.stream().distinct().toList());

                // 없어지면 놓는다
                server.execute("kill @e[type=minecraft:pig]");
                server.tick(30);   // 죽는 모습(20틱) 뒤에 월드에서 빠진다
                bridge.resync();
                assertEquals(0, bridge.heldCount(), "월드에서 없어진 엔티티는 놓는다");
            } finally {
                bridge.stop();
            }
        }
    }

    /**
     * T-181: 접속 때 서버가 보내는 탭 목록 패킷(동작 6개)이 라이브러리를 지난다 — 프로필(GameProfile)이 실리고, 라이브러리가 바꾼 표시 이름이
     * 클라이언트에 간다. NMS 플레이어에는 GameProfile 형식 필드가 하나(ProtocolLib WrappedGameProfile.fromPlayer 가 형식으로 찾는다).
     */
    @Test
    void tabListPacketsAtJoinPassTheLibraryWithTheProfile() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Lib");
            server.tick(2);
            tp.sync();
            var handle = ((CraftPlayer) Bukkit.getPlayer("Lib")).getHandle();
            assertEquals("Lib", handle.getGameProfile().name());
            assertEquals(Bukkit.getPlayer("Lib").getUniqueId(), handle.getGameProfile().id());
            List<Field> profileFields = new java.util.ArrayList<>();
            for (Class<?> k = handle.getClass(); k != null; k = k.getSuperclass()) {
                for (Field f : k.getDeclaredFields()) if (f.getType() == com.mojang.authlib.GameProfile.class) profileFields.add(f);
            }
            assertEquals(1, profileFields.size(), "GameProfile 형식 필드는 하나: " + profileFields);

            var shimClass = net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.class;
            ProtocolLibBridge bridge = ProtocolLibBridge.start(owner(), () -> List.of(shimClass));
            try {
                bridge.resync();
                assertEquals(Set.of(PacketTypes.Clientbound.PLAYER_INFO_UPDATE), bridge.types());
                List<Seen> seen = install(connectionOf("Lib"), packet -> {
                    if (!(packet instanceof net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket p)
                            || !p.actions().contains(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER)) {
                        return packet;
                    }
                    // 라이브러리처럼 항목을 바꿔 다시 담는다: 표시 이름에 머리말
                    var entries = p.entries().stream().map(e -> new net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Entry(e.profileId(),
                            e.profile(), e.listed(), e.latency(), e.gameMode(), net.minecraft.network.chat.Component.literal("[VIP] " + e.profile().name()),
                            e.showHat(), e.listOrder(), e.chatSession())).toList();
                    var actions = java.util.EnumSet.copyOf(p.actions());
                    actions.add(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME);
                    return net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.of(actions, entries);
                });
                tp.clearReceived();
                TestPlayer other = server.join("Newbie");
                server.tick(2);   // 다른 플레이어에게 알리는 것은 틱에서
                var got = tp.awaitPacket(PacketTypes.Clientbound.PLAYER_INFO_UPDATE,
                        u -> u.entries().stream().anyMatch(e -> "Newbie".equals(e.name())));
                var entry = got.entries().stream().filter(e -> "Newbie".equals(e.name())).findFirst().orElseThrow();
                assertEquals("[VIP] Newbie", entry.displayName().plainText(), "라이브러리가 바꾼 표시 이름이 나간다");
                assertEquals(other.player().uniqueId(), entry.uuid());

                var lib = seen.stream().map(Seen::packet).filter(shimClass::isInstance).map(shimClass::cast)
                        .filter(p -> p.newEntries().stream().anyMatch(e -> e.profile() != null && "Newbie".equals(e.profile().name())))
                        .findFirst().orElseThrow(() -> new AssertionError("라이브러리가 새 플레이어의 탭 목록 패킷을 봐야 한다: " + seen));
                assertTrue(lib.actions().contains(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action.INITIALIZE_CHAT));
                assertEquals(other.player().uniqueId(), lib.newEntries().getFirst().profile().id());
                var newbieHandle = ((CraftPlayer) Bukkit.getPlayer("Newbie")).getHandle();
                assertSame(newbieHandle.getGameProfile(), lib.newEntries().getFirst().profile(), "Paper 처럼 그 플레이어의 같은 GameProfile 객체");

                // 검토 R1: 게임 모드만 바꾸는 갱신 패킷도 Paper Entry(ServerPlayer) 처럼 이름·listed=true·지연이 채워져 보인다
                seen.clear();
                Bukkit.getPlayer("Newbie").setGameMode(org.bukkit.GameMode.CREATIVE);
                server.tick(2);
                tp.awaitPacket(PacketTypes.Clientbound.PLAYER_INFO_UPDATE,
                        u -> u.actions().contains(org.domi.furnace.api.packet.clientbound.ClientboundPlayerInfoUpdatePacket.Action.UPDATE_GAME_MODE));
                var mode = seen.stream().map(Seen::packet).filter(shimClass::isInstance).map(shimClass::cast)
                        .filter(q -> q.actions().equals(java.util.EnumSet.of(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action.UPDATE_GAME_MODE)))
                        .findFirst().orElseThrow(() -> new AssertionError("라이브러리가 게임 모드 갱신을 봐야 한다: " + seen));
                var me = mode.entries().getFirst();
                assertSame(newbieHandle.getGameProfile(), me.profile());
                assertEquals("Newbie", me.profile().name());
                assertTrue(me.listed(), "Paper: 접속자는 listed=true");
                assertEquals(other.player().ping(), me.latency());
                assertEquals(net.minecraft.world.level.GameType.CREATIVE, me.gameMode());
                assertTrue(mode.newEntries().isEmpty());
            } finally {
                bridge.stop();
            }
        }
    }

    /** 검토 R2: authlib 이 없으면 다리가 종류 이름과 함께 켜는 법(설정 키·호스트)을 INFO 로 한 번 남긴다. */
    @Test
    void withoutAuthlibTheBridgeLogsHowToEnableTabListPackets() throws Exception {
        try (FurnaceTestServer server = start()) {
            List<String> logged = new java.util.concurrent.CopyOnWriteArrayList<>();
            // 플러그인 로거는 핸들러를 거치지 않고 서버 로그로 바로 넘긴다 — 거르개 자리에서 본다
            var logger = owner().logger();
            var oldFilter = logger.getFilter();
            logger.setFilter(r -> { logged.add(r.getMessage()); return true; });
            org.domi.furnace.compat.nms.Profiles.simulateMissingForTest(true);
            ProtocolLibBridge bridge = ProtocolLibBridge.start(owner(), () -> List.of(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.class));
            try {
                bridge.resync();
                assertEquals(Set.of(), bridge.types(), "되돌리지 못하는 종류는 듣지 않는다");
                String line = logged.stream().filter(m -> m.contains("minecraft:player_info_update")).findFirst()
                        .orElseThrow(() -> new AssertionError("탭 목록 종류를 적은 줄이 있어야 한다: " + logged));
                assertTrue(line.contains("minecraft:player_info_update — " + org.domi.furnace.compat.nms.Profiles.missing()), line);
                assertTrue(line.contains("plugins.compat.libraries.mojang=true") && line.contains("libraries.minecraft.net"), line);
                assertFalse(line.contains("플러그인이 보낸 것은 보인다"), line);
                bridge.resync();
                assertEquals(1, logged.stream().filter(m -> m.contains("minecraft:player_info_update")).count(), "한 번만");
            } finally {
                bridge.stop();
                org.domi.furnace.compat.nms.Profiles.simulateMissingForTest(false);
                logger.setFilter(oldFilter);
            }
        }
    }

    /**
     * T-182: 서버가 보내는 청크 패킷이 라이브러리를 지난다(ProtocolLib MAP_CHUNK — 블록 숨기기 플러그인의 길). 손대지 않으면 원래 바이트 그대로,
     * 구역 데이터(buffer)를 바꿔 넣으면 클라이언트가 바뀐 바이트를 받는다. 변환 비용(되돌리기 + 비교)을 한 번 재서 남긴다.
     */
    @Test
    void chunkPacketsPassTheLibraryWhichCanRewriteTheSections() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Lib");
            server.tick(2);
            tp.sync();
            var world = Bukkit.getWorlds().getFirst();
            var loc = Bukkit.getPlayer("Lib").getLocation();
            int cx = loc.getBlockX() >> 4, cz = loc.getBlockZ() >> 4;
            // 접속 직후라 주변 청크가 아직 흘러 들어온다: 다시 보낸 그 청크만 본다
            java.util.function.Predicate<org.domi.furnace.api.packet.clientbound.ClientboundLevelChunkWithLightPacket> here = p -> p.x() == cx && p.z() == cz;

            // 바탕: 라이브러리 없이 다시 보낸 청크
            tp.clearReceived();
            assertTrue(world.refreshChunk(cx, cz));
            server.tick(2);
            var plain = tp.awaitPacket(PacketTypes.Clientbound.LEVEL_CHUNK_WITH_LIGHT, here);

            var shimClass = net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket.class;
            ProtocolLibBridge bridge = ProtocolLibBridge.start(owner(), () -> List.of(shimClass));
            try {
                bridge.resync();
                assertEquals(Set.of(PacketTypes.Clientbound.LEVEL_CHUNK_WITH_LIGHT), bridge.types());
                byte[][] rewrite = {null};
                List<Seen> seen = install(connectionOf("Lib"), packet -> {
                    if (rewrite[0] == null || !shimClass.isInstance(packet)) return packet;
                    // ProtocolLib WrappedLevelChunkData.ChunkData.setBuffer 처럼 byte[] 필드를 반사로 바꾼다
                    var data = shimClass.cast(packet).getChunkData();
                    try {
                        for (Field f : data.getClass().getDeclaredFields()) {
                            if (f.getType() == byte[].class) {
                                f.setAccessible(true);
                                f.set(data, rewrite[0]);
                            }
                        }
                    } catch (ReflectiveOperationException e) {
                        throw new AssertionError(e);
                    }
                    return packet;
                });

                // 손대지 않는 리스너: 같은 청크가 같은 값으로
                tp.clearReceived();
                assertTrue(world.refreshChunk(cx, cz));
                server.tick(2);
                var same = tp.awaitPacket(PacketTypes.Clientbound.LEVEL_CHUNK_WITH_LIGHT, here);
                assertEquals(plain, same, "손대지 않으면 원래 값 그대로");
                assertTrue(seen.stream().anyMatch(s -> shimClass.isInstance(s.packet())), "라이브러리가 청크 패킷을 본다");

                // 구역 데이터를 바꾸는 리스너(블록 숨기기처럼): 모든 구역을 돌 하나짜리 팔레트로
                int sections = (world.getMaxHeight() - world.getMinHeight()) >> 4;
                int stone = net.minecraft.world.level.block.Block.getId(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                var out = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                for (int i = 0; i < sections; i++) {
                    out.writeShort(4096);                 // 블록 수
                    out.writeByte(0);                     // 블록 상태: 값 하나(비트 0, 값, 긴 배열 길이 0)
                    out.writeVarInt(stone);
                    out.writeVarInt(0);
                    out.writeByte(0);                     // 생물 군계: 값 하나
                    out.writeVarInt(0);
                    out.writeVarInt(0);
                }
                rewrite[0] = new byte[out.readableBytes()];
                out.readBytes(rewrite[0]);
                tp.clearReceived();
                assertTrue(world.refreshChunk(cx, cz));
                server.tick(2);
                var changed = tp.awaitPacket(PacketTypes.Clientbound.LEVEL_CHUNK_WITH_LIGHT, here);
                var chunkData = changed.chunkData();
                org.junit.jupiter.api.Assertions.assertArrayEquals(rewrite[0], (byte[]) chunkData.get("buffer"), "라이브러리가 바꾼 구역 데이터가 나간다");
                assertEquals(plain.chunkData().get("heightmaps"), chunkData.get("heightmaps"), "다른 값은 그대로");
                assertEquals(plain.lightData(), changed.lightData());

                // 변환 비용: 되돌리기(Furnace → shim) + 비교용 변환(shim → Furnace) 한 번씩
                int n = 50;
                long t0 = System.nanoTime();
                for (int i = 0; i < n; i++) {
                    var s = org.domi.furnace.compat.nms.PacketDelivery.fromFurnace(plain);
                    org.domi.furnace.compat.nms.PacketDelivery.convert(s);
                }
                System.out.printf("[T-182] 청크 패킷 하나 변환(되돌리기+비교 변환) 평균 %.1f µs, buffer %d 바이트%n",
                        (System.nanoTime() - t0) / 1000.0 / n, ((byte[]) plain.chunkData().get("buffer")).length);
            } finally {
                bridge.stop();
            }
        }
    }

    @Test
    void withoutAnInjectedChannelNothingChanges() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Raw");
            server.tick(2);
            tp.sync();
            ProtocolLibBridge bridge = ProtocolLibBridge.start(owner(), () -> List.of(net.minecraft.network.protocol.game.ClientboundSetTimePacket.class));
            try {
                bridge.resync();
                tp.clearReceived();
                // 채널을 갈아 끼우지 않은 연결(아직 주입 전) — 원래 패킷 그대로
                Furnace.server().packets().send(tp.player(), new ClientboundSetTimePacket(5L, 6L));
                assertEquals(6L, tp.awaitPacket(PacketTypes.Clientbound.SET_TIME, t -> t.gameTime() == 5L).dayTime());
            } finally {
                bridge.stop();
            }
        }
    }
}
