package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.handler.codec.MessageToByteEncoder;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.event.EventPriority;
import org.domi.furnace.api.packet.PacketDirection;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 플러그인이 접속의 netty 파이프라인에 단 처리기({@code channel.pipeline().addBefore("packet_handler", …)}, 채널은 바꾸지 않는다)가 Paper 처럼 그 접속의
 * 모든 패킷을 보고·바꾸고·버리고·더 보내는가. 처리기가 없으면 원래의 빠른 길인가.
 */
class PipelineTapTest {

    @TempDir
    Path tmp;

    private FurnaceTestServer server;
    private TestPlayer tp;
    private Connection c;
    private org.domi.furnace.api.entity.Player player;

    @BeforeEach
    void start() throws Exception {
        // 호환 계층은 버킷 플러그인이 있을 때만 켜진다 — 빈 플러그인 하나
        Path jar = JarCompiler.jar(tmp.resolve("pt.jar"), "name: Pt\nversion: '1'\nmain: pt.P\napi-version: '1.20'\n",
                Map.of("pt.P", "package pt; public final class P extends org.bukkit.plugin.java.JavaPlugin {}"), Set.of());
        server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
        tp = server.join("Tap");
        server.tick(2);
        tp.sync();
        c = ((CraftPlayer) Bukkit.getPlayer("Tap")).getHandle().connection.compatConnection();
        player = tp.player();
    }

    @AfterEach
    void stop() throws Exception {
        if (server != null) server.close();
    }

    /** 흔한 플러그인 처리기: 본 것을 적고, 나가는·들어오는 패킷을 함수가 바꾼다(null 이면 넘기지 않는다). */
    private static class Handler extends ChannelDuplexHandler {
        final List<Object> out = new CopyOnWriteArrayList<>();
        final List<Object> in = new CopyOnWriteArrayList<>();
        final Set<String> threads = java.util.concurrent.ConcurrentHashMap.newKeySet();
        volatile boolean primary;
        Function<Object, Object> onWrite = p -> p;
        Function<Object, Object> onRead = p -> p;

        @Override
        public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
            out.add(msg);
            note();
            Object to = onWrite.apply(msg);
            if (to != null) super.write(ctx, to, promise);
        }

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
            in.add(msg);
            note();
            Object to = onRead.apply(msg);
            if (to != null) super.channelRead(ctx, to);
        }

        private void note() {
            threads.add(Thread.currentThread().getName());
            primary |= Bukkit.isPrimaryThread();
        }

        <T> List<T> sent(Class<T> type) { return out.stream().filter(type::isInstance).map(type::cast).toList(); }

        <T> List<T> read(Class<T> type) { return in.stream().filter(type::isInstance).map(type::cast).toList(); }
    }

    private Handler add() {
        Handler h = new Handler();
        c.channel.pipeline().addBefore("packet_handler", "pt_handler", h);
        return h;
    }

    /** 채팅 줄(시스템 메시지)의 글자. */
    private static String text(Object packet) {
        return packet instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket s && s.content() != null ? net.minecraft.network.chat.Component.Serializer.fromJson(s.content()).getString() : null;
    }

    private static net.minecraft.network.protocol.game.ClientboundSystemChatPacket chat(String text) {
        return new net.minecraft.network.protocol.game.ClientboundSystemChatPacket(net.minecraft.network.chat.Component.literal(text), false);
    }

    private void settle() {
        tp.sync();
        tp.flushReceived();
    }

    /** 클라이언트가 실제로 받은 채팅 줄(TestPlayer#messageLines 는 처리기보다 앞선 자리에서 모은다). */
    private List<String> lines() { return tp.received(PacketTypes.Clientbound.SYSTEM_CHAT).stream().map(m -> m.message().plainText()).toList(); }

    private void say(String text) { player.sendMessage(org.domi.furnace.api.text.Text.text(text)); }

    private static org.domi.furnace.api.packet.clientbound.ClientboundSetTimePacket time(long t) {
        return new org.domi.furnace.api.packet.clientbound.ClientboundSetTimePacket(t, t);
    }

    @Test
    void handlerSeesChangesAndDropsWhatTheServerSends() throws Exception {
        assertFalse(c.compatHandlersSeeOutbound(), "처리기가 없으면 걸개도 없다");
        Handler h = add();
        assertTrue(c.compatHandlersSeeOutbound());
        assertTrue(c.compatHandlersSeeInbound());
        h.onWrite = p -> "drop".equals(text(p)) ? null : "change".equals(text(p)) ? chat("changed") : p;
        tp.clearReceived();
        say("keep");
        say("drop");
        say("change");
        say("end");
        settle();
        assertEquals(List.of("keep", "changed", "end"), lines());
        assertEquals(List.of("keep", "drop", "change", "end"), h.out.stream().map(PipelineTapTest::text).filter(java.util.Objects::nonNull).toList());
        assertFalse(h.primary, "처리기는 네트워크 스레드로 돈다");
        assertEquals(1, h.threads.size(), "늘 같은 네트워크 스레드다: " + h.threads);
    }

    /** 탭 목록 플러그인의 방법: 다른 플레이어가 들어올 때 서버가 보내는 ADD_PLAYER 를 항목마다 이름을 꾸민 새 패킷으로 바꾼다. */
    @Test
    void joiningPlayersTabEntryCanBeRewritten() throws Exception {
        Handler h = add();
        h.onWrite = p -> {
            if (!(p instanceof net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket info)) return p;
            List<net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Entry> entries = new ArrayList<>();
            for (var e : info.entries()) {
                entries.add(new net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Entry(e.profileId(), e.profile(), e.listed(), e.latency(), e.gameMode(),
                        net.minecraft.network.chat.Component.literal("*" + (e.profile() == null ? "" : e.profile().getName())), e.chatSession()));
            }
            return new net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket(info.actions(), entries);
        };
        tp.clearReceived();
        try (TestPlayer other = server.join("Other")) {
            server.tick(2);
            var added = tp.received(PacketTypes.Clientbound.PLAYER_INFO_UPDATE).stream().filter(p -> p.toString().contains("ADD_PLAYER")).toList();
            assertEquals(1, added.size(), "탭 목록에 넣는 패킷: " + added);
            var e = added.getFirst().entries().getFirst();
            assertEquals(other.uuid(), e.uuid());
            assertEquals("*Other", e.displayName().plainText());
        }
    }

    @Test
    void extraPacketsKeepTheirOrder() throws Exception {
        Handler h = new Handler() {
            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
                if ("a".equals(text(msg))) {
                    ctx.write(chat("before"));
                    super.write(ctx, msg, promise);
                    ctx.write(chat("after"));
                    return;
                }
                if ("b".equals(text(msg))) c.send(chat("nested"));   // 처리기 안에서 보통 방법으로 보내기
                super.write(ctx, msg, promise);
            }
        };
        c.channel.pipeline().addBefore("packet_handler", "pt_handler", h);
        tp.clearReceived();
        say("a");
        say("b");
        say("end");
        settle();
        assertEquals(List.of("before", "a", "after", "nested", "b", "end"), lines());
        assertEquals(1, h.out.stream().filter(p -> "nested".equals(text(p))).count(), "안에서 보낸 것도 한 번 본다");
    }

    @Test
    void pluginPacketsPassOnceAsTheSameObjectInCallOrder() throws Exception {
        Handler h = add();
        tp.clearReceived();
        Packet<?> mine = chat("mine");
        say("one");
        c.send(mine);
        say("two");
        c.channel.writeAndFlush(chat("raw"));
        say("three");
        settle();
        assertEquals(List.of("one", "mine", "two", "raw", "three"), lines());
        var seen = h.out.stream().filter(p -> "mine".equals(text(p))).toList();
        assertEquals(1, seen.size());
        assertSame(mine, seen.getFirst(), "플러그인이 보낸 객체 그대로 본다");
        assertEquals(1, h.threads.size(), "플러그인이 보낸 것도 네트워크 스레드에서 본다: " + h.threads);
    }

    @Test
    void bundleIsSeenWholeAndCanBeEdited() throws Exception {
        Handler h = add();
        h.onWrite = p -> {
            if (!(p instanceof ClientboundBundlePacket b)) return p;
            List<Packet<net.minecraft.network.protocol.game.ClientGamePacketListener>> kept = new ArrayList<>();
            for (var sub : b.subPackets()) if (!(sub instanceof ClientboundSetTimePacket t && t.getGameTime() == 2)) kept.add(sub);
            kept.add(new ClientboundSetTimePacket(9, 9, false));
            return new ClientboundBundlePacket(kept);
        };
        server.tick(1);
        tp.sync();
        tp.clearReceived();
        player.sendPacketBundle(time(1), time(2), time(3));
        settle();
        assertEquals(1, h.sent(ClientboundBundlePacket.class).size(), "묶음 하나로 본다");
        assertEquals(List.of(1L, 3L, 9L), tp.received(PacketTypes.Clientbound.SET_TIME).stream().map(t -> t.gameTime()).filter(t -> t < 10).toList());

        h.onWrite = p -> p instanceof ClientboundBundlePacket ? null : p;
        tp.clearReceived();
        player.sendPacketBundle(time(4), time(5));
        say("alive");
        settle();
        assertTrue(tp.received(PacketTypes.Clientbound.SET_TIME).stream().noneMatch(t -> t.gameTime() == 4 || t.gameTime() == 5), "묶음을 버린다");
        assertTrue(tp.isConnected());
    }

    private static org.domi.furnace.api.packet.clientbound.ClientboundSetHealthPacket food(int food) {
        return new org.domi.furnace.api.packet.clientbound.ClientboundSetHealthPacket(20f, food, 5f);
    }

    /** 값을 그대로 넘기거나 {@code food} 필드를 리플렉션으로 고쳐 같은 객체를 넘기는 처리기. */
    private static void setFood(Object packet, int food) {
        try {
            var f = ClientboundSetHealthPacket.class.getDeclaredField("food");
            f.setAccessible(true);
            f.setInt(packet, food);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** 처리기가 받은 shim 의 필드를 리플렉션으로 고치고 같은 객체를 넘겨도(흔한 플러그인 방법) 고친 값이 나간다. 값이 숫자뿐인 패킷은 되돌려 견주지 않는 짧은 길이 있다. */
    @Test
    void editingNumbersInsideTheSamePacketObjectReachesTheClient() throws Exception {
        Handler h = add();
        java.util.function.Consumer<Object> edit = p -> {
            if (p instanceof ClientboundSetHealthPacket t && t.getFood() == -72) setFood(t, -73);
        };
        h.onWrite = p -> {
            if (p instanceof ClientboundBundlePacket b) b.subPackets().forEach(edit);
            else edit.accept(p);
            return p;
        };
        tp.clearReceived();
        player.sendPacket(food(-71));
        player.sendPacket(food(-72));
        player.sendPacketBundle(food(-72), food(-74));
        settle();
        assertEquals(List.of(-71, -73, -73, -74), tp.received(PacketTypes.Clientbound.SET_HEALTH).stream().map(t -> t.food()).filter(t -> t < 0).toList());
    }

    /** 같은 패킷이 여러 접속에 나가면 처리기는 같은 객체를 다시 볼 수 있지만, 앞에서 고친 것은 다음 것에 남지 않는다. */
    @Test
    void anEditedPacketObjectIsNeverShownAgain() throws Exception {
        Handler h = add();
        List<Integer> seen = new CopyOnWriteArrayList<>();
        h.onWrite = p -> {
            if (!(p instanceof ClientboundSetHealthPacket t) || t.getFood() >= 0) return p;
            seen.add(t.getFood());
            if (seen.size() == 1 || seen.size() == 4) setFood(t, -90 - seen.size());
            return p;
        };
        var same = food(-72);   // 서버가 여러 접속에 내는 패킷처럼 같은 값이 거듭 걸개를 지난다
        List<Integer> sent = new CopyOnWriteArrayList<>();
        PipelineTap tap = new PipelineTap(c, player);
        c.channel.eventLoop().submit(() -> {
            for (int i = 0; i < 5; i++) sent.add(((org.domi.furnace.api.packet.clientbound.ClientboundSetHealthPacket) tap.outbound(same)).food());
        }).get(10, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals(List.of(-72, -72, -72, -72, -72), seen, "처리기는 늘 서버가 보낸 값을 본다");
        assertEquals(List.of(-91, -72, -72, -94, -72), sent);
        var objects = h.sent(ClientboundSetHealthPacket.class).stream().filter(t -> t.getFood() < 0).toList();
        assertSame(objects.get(1), objects.get(2), "손대지 않은 객체는 다시 쓴다(Paper 도 한 객체를 모든 접속에 보낸다)");
    }

    @Test
    void handlerSeesChangesAndDropsWhatTheClientSends() throws Exception {
        Handler h = add();
        h.onRead = p -> p instanceof ServerboundChatCommandPacket cmd
                ? cmd.command().equals("drop") ? null : cmd.command().equals("change") ? new ServerboundChatCommandPacket("changed", cmd.timeStamp(), cmd.salt(), cmd.argumentSignatures(), cmd.lastSeenMessages()) : p : p;
        List<String> got = new CopyOnWriteArrayList<>();
        var owner = org.domi.furnace.compat.paper.PipelineTapTestSupport.owner("Pt");
        Furnace.server().packets().listen(owner, PacketTypes.Serverbound.CHAT_COMMAND, EventPriority.MONITOR, e -> got.add(e.packet().command()));
        tp.command("keep");
        tp.command("drop");
        tp.command("change");
        settle();
        assertEquals(List.of("keep", "changed"), got, "서버가 처리할 패킷");
        assertEquals(List.of("keep", "drop", "change"), h.read(ServerboundChatCommandPacket.class).stream().map(ServerboundChatCommandPacket::command).toList());
        assertFalse(h.primary);
    }

    @Test
    void removingTheHandlerReturnsToTheFastPath() throws Exception {
        Handler h = add();
        c.channel.pipeline().remove("pt_handler");
        assertFalse(c.compatHandlersSeeOutbound());
        assertFalse(c.compatHandlersSeeInbound());
        assertNull(((VirtualChannel) c.channel).loop());
        tp.clearReceived();
        say("quiet");
        settle();
        assertEquals(List.of("quiet"), lines());
        assertTrue(h.out.isEmpty());

        // ctx.pipeline() 으로 스스로 빠지면 알림이 없다 — 그래도 패킷은 그대로 흐르고, 조금 뒤 걸개가 떨어진다
        ChannelDuplexHandler self = new ChannelDuplexHandler() {
            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
                super.write(ctx, msg, promise);
                ctx.pipeline().remove(this);
            }
        };
        c.channel.pipeline().addBefore("packet_handler", "self", self);
        for (int i = 0; i < 600; i++) say("n" + i);
        settle();
        assertFalse(c.compatHandlersSeeOutbound(), "빠진 처리기 때문에 걸개가 남지 않는다");
        assertEquals(601, lines().size());
    }

    @Test
    void failingHandlerDoesNotLoseThePacketOrTheConnection() throws Exception {
        Handler h = add();
        h.onWrite = p -> {
            if ("boom".equals(text(p))) throw new IllegalStateException("handler bug");
            return p;
        };
        h.onRead = p -> {
            if (p instanceof ServerboundChatCommandPacket) throw new IllegalStateException("handler bug");
            return p;
        };
        List<String> got = new CopyOnWriteArrayList<>();
        Furnace.server().packets().listen(org.domi.furnace.compat.paper.PipelineTapTestSupport.owner("Pt"), PacketTypes.Serverbound.CHAT_COMMAND, EventPriority.MONITOR,
                e -> got.add(e.packet().command()));
        tp.clearReceived();
        say("boom");
        say("next");
        tp.command("list");
        settle();
        assertEquals(List.of("boom", "next"), lines().subList(0, 2));
        assertEquals(List.of("list"), got);
        assertTrue(tp.isConnected());
    }

    @Test
    void inboundOnlyHandlerDoesNotUnpackOutboundPackets() throws Exception {
        c.channel.pipeline().addAfter("decoder", "reader", new ChannelInboundHandlerAdapter() {
            @Override
            public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception { super.channelRead(ctx, msg); }
        });
        assertTrue(c.compatHandlersSeeInbound());
        assertFalse(c.compatHandlersSeeOutbound());
        tp.clearReceived();
        c.send(chat("direct"));
        settle();
        assertEquals(List.of("direct"), lines());
    }

    @Test
    void byteLevelHandlersAreLeftAloneAndObjectHandlersStillWork() throws Exception {
        List<Object> bytes = new CopyOnWriteArrayList<>();
        c.channel.pipeline().addBefore("encoder", "byte_out", new MessageToByteEncoder<ByteBuf>() {
            @Override
            protected void encode(ChannelHandlerContext ctx, ByteBuf msg, ByteBuf out) { bytes.add(msg); }
        });
        c.channel.pipeline().addBefore("decoder", "byte_in", new ChannelInboundHandlerAdapter() {
            @Override
            public void channelRead(ChannelHandlerContext ctx, Object msg) {
                bytes.add(msg);
                ctx.fireChannelRead(((ByteBuf) msg).retain());   // 패킷 객체를 받으면 ClassCastException
            }
        });
        assertFalse(c.compatHandlersSeeOutbound(), "바이트 처리기만으로는 걸개를 걸지 않는다");
        assertFalse(c.compatHandlersSeeInbound());
        Handler h = add();
        tp.clearReceived();
        say("hello");
        c.send(chat("plugin"));
        tp.command("list");
        settle();
        assertEquals(List.of("hello", "plugin"), lines().subList(0, 2));
        assertEquals(1, h.read(ServerboundChatCommandPacket.class).size());
        assertTrue(bytes.isEmpty(), "패킷 객체를 바이트 처리기에 주지 않는다: " + bytes);
    }

    @Test
    void chunksPassThroughTheHandlerIntactAndCanBeDropped() throws Exception {
        for (int i = 0; i < 40; i++) server.tick(1);
        settle();
        Handler h = add();
        PacketType<?> chunk = PacketTypes.byName(PacketDirection.CLIENTBOUND, "minecraft:level_chunk_with_light");
        assertNotNull(chunk);
        tp.clearReceived();
        var at = player.location();
        server.api().world(at.world()).refreshChunk((int) Math.floor(at.x()) >> 4, (int) Math.floor(at.z()) >> 4);
        server.tick(2);
        assertEquals(1, tp.received(chunk).size());
        assertEquals(1, h.sent(net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket.class).size(), "청크도 처리기를 지난다");
        h.onWrite = p -> p instanceof net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket ? null : p;
        tp.clearReceived();
        server.api().world(at.world()).refreshChunk((int) Math.floor(at.x()) >> 4, (int) Math.floor(at.z()) >> 4);
        server.tick(2);
        assertEquals(0, tp.received(chunk).size());
        assertTrue(tp.isConnected());
        assertEquals(0, tp.decodeFailures());
    }
}
