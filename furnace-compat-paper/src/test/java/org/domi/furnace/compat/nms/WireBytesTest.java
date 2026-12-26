package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import io.papermc.paper.network.ChannelInitializeListenerHolder;
import io.papermc.paper.network.ConnectionEvent;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import net.kyori.adventure.key.Key;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.event.EventPriority;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 접속이 열릴 때 통로의 바이트 자리("decoder"·"encoder" 앞)에 끼어드는 플러그인 — 핸드셰이크부터 모든 패킷의 본문을 보고·바꾸고·버리고·더 넣는가.
 * 끼어드는 플러그인이 없으면 접속에 아무것도 더하지 않는가.
 */
class WireBytesTest {

    private static final Key KEY = Key.key("test", "bytes");

    @TempDir
    Path tmp;

    private FurnaceTestServer server;
    private Runnable undo = () -> { };

    @BeforeEach
    void start() throws Exception {
        Path jar = JarCompiler.jar(tmp.resolve("pt.jar"), "name: Pt\nversion: '1'\nmain: pt.P\napi-version: '1.20'\n",
                Map.of("pt.P", "package pt; public final class P extends org.bukkit.plugin.java.JavaPlugin {}"), Set.of());
        server = FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
    }

    @AfterEach
    void stop() throws Exception {
        ChannelInitializeListenerHolder.removeListener(KEY);
        undo.run();
        if (server != null) server.close();
    }

    /** 바이트 처리기 한 쌍. 본 본문을 적고 함수가 바꾼다(null 이면 버린다). */
    private static class Bytes {
        final List<byte[]> in = new CopyOnWriteArrayList<>(), out = new CopyOnWriteArrayList<>();
        final Set<Thread> threads = java.util.concurrent.ConcurrentHashMap.newKeySet();
        final List<Throwable> errors = new CopyOnWriteArrayList<>();
        final List<Object> events = new CopyOnWriteArrayList<>();
        volatile boolean swallow;
        volatile Channel channel;
        volatile ChannelHandlerContext reader, writer;
        UnaryOperator<byte[]> onRead = b -> b, onWrite = b -> b;

        void addTo(Channel ch) {
            channel = ch;
            ch.pipeline().addBefore("decoder", "t_in", new ChannelInboundHandlerAdapter() {
                @Override
                public void handlerAdded(ChannelHandlerContext ctx) { reader = ctx; }

                @Override
                public void channelRead(ChannelHandlerContext ctx, Object msg) {
                    byte[] b = take((ByteBuf) msg);
                    in.add(b);
                    b = onRead.apply(b);
                    if (b != null) ctx.fireChannelRead(Unpooled.wrappedBuffer(b));
                }

                @Override
                public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
                    errors.add(cause);
                    if (!swallow) ctx.fireExceptionCaught(cause);
                }

                @Override
                public void userEventTriggered(ChannelHandlerContext ctx, Object event) {
                    events.add(event);
                    ctx.fireUserEventTriggered(event);
                }
            });
            ch.pipeline().addBefore("encoder", "t_out", new ChannelDuplexHandler() {
                @Override
                public void handlerAdded(ChannelHandlerContext ctx) { writer = ctx; }

                @Override
                public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
                    byte[] b = take((ByteBuf) msg);
                    out.add(b);
                    b = onWrite.apply(b);
                    if (b == null) promise.setSuccess();
                    else ctx.write(Unpooled.wrappedBuffer(b), promise);
                }
            });
        }

        private byte[] take(ByteBuf b) {
            threads.add(Thread.currentThread());
            byte[] a = new byte[b.readableBytes()];
            b.readBytes(a);
            b.release();
            return a;
        }

        long seen(List<byte[]> where, String text) { return where.stream().filter(b -> has(b, text)).count(); }
    }

    private static boolean has(byte[] b, String text) {
        return new String(b, StandardCharsets.ISO_8859_1).contains(new String(text.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1));
    }

    /** 길이가 같은 글자로 바꾼 본문. */
    private static byte[] swap(byte[] b, String from, String to) {
        return new String(b, StandardCharsets.ISO_8859_1).replace(from, to).getBytes(StandardCharsets.ISO_8859_1);
    }

    private static Bytes listen() {
        Bytes h = new Bytes();
        ChannelInitializeListenerHolder.addListener(KEY, h::addTo);
        return h;
    }

    private static Connection connection(String name) { return ((CraftPlayer) Bukkit.getPlayer(name)).getHandle().connection.compatConnection(); }

    private static Channel real(TestPlayer p) { return (Channel) Internals.get().connection(p.player()).channel(); }

    private static void settle(TestPlayer p) {
        p.sync();
        p.flushReceived();
    }

    private static List<String> lines(TestPlayer p) {
        return p.received(PacketTypes.Clientbound.SYSTEM_CHAT).stream().map(m -> m.message().plainText()).toList();
    }

    private static void say(TestPlayer p, String text) { p.player().sendMessage(org.domi.furnace.api.text.Text.text(text)); }

    private List<String> commands() {
        List<String> got = new CopyOnWriteArrayList<>();
        Furnace.server().packets().listen(org.domi.furnace.compat.paper.PipelineTapTestSupport.owner("Pt"), PacketTypes.Serverbound.CHAT_COMMAND,
                EventPriority.MONITOR, e -> got.add(e.packet().command()));
        return got;
    }

    @Test
    void nothingIsAddedWithoutAHook() throws Exception {
        try (TestPlayer p = server.join("Plain")) {
            assertNull(real(p).pipeline().get(WireLink.NAME));
            assertNull(WireLink.of(real(p)));
        }
        listen();
        ChannelInitializeListenerHolder.removeListener(KEY);
        try (TestPlayer p = server.join("Plain2")) {
            assertNull(real(p).pipeline().get(WireLink.NAME), "리스너를 빼면 다음 접속부터 다시 빈 통로");
        }
    }

    @Test
    void handlersSeeTheWholeConversationFromTheHandshake() throws Exception {
        Bytes h = listen();
        try (TestPlayer p = server.join("Whole")) {
            settle(p);
            assertEquals(0, h.in.getFirst()[0], "첫 본문은 핸드셰이크(id 0)");
            assertEquals(1, h.seen(List.of(h.in.get(1)), "Whole"), "다음은 로그인 시작");
            assertTrue(h.seen(h.out, "minecraft:worldgen/biome") >= 1, "login 패킷에 실린 레지스트리도 지난다");
            assertEquals(1, h.threads.size(), "늘 그 접속의 네트워크 스레드다");
            assertSame(h.channel, connection("Whole").channel, "들어온 뒤의 Connection.channel 도 같은 채널이다");
            List<String> names = h.channel.pipeline().names();
            assertTrue(names.indexOf("splitter") < names.indexOf("t_in") && names.indexOf("t_in") + 1 == names.indexOf("decoder")
                    && names.indexOf("decoder") < names.indexOf("prepender") && names.indexOf("prepender") < names.indexOf("t_out")
                    && names.indexOf("t_out") + 1 == names.indexOf("encoder") && names.indexOf("encoder") < names.indexOf("packet_handler"), names.toString());
            assertTrue(h.errors.isEmpty(), h.errors.toString());
        }
    }

    @Test
    void bodiesCanBeChangedDroppedAndAddedBothWays() throws Exception {
        Bytes h = listen();
        h.onWrite = b -> has(b, "drop") ? null : swap(b, "aaaa", "bbbb");
        h.onRead = b -> has(b, "dropme") ? null : swap(b, "cccc", "dddd");
        try (TestPlayer p = server.join("Edit")) {
            List<String> got = commands();
            settle(p);
            p.clearReceived();
            say(p, "keep");
            say(p, "drop");
            say(p, "aaaa");
            p.command("dropme");
            p.command("cccc");
            settle(p);
            assertEquals(List.of("keep", "bbbb"), lines(p).subList(0, 2));
            assertEquals(List.of("dddd"), got);

            // 다른 스레드에서 자기 자리의 문맥으로 더 넣고 더 보낸다(버전을 바꾸는 플러그인이 새 패킷을 만드는 방법)
            byte[] chat = h.out.stream().filter(b -> has(b, "keep")).findFirst().orElseThrow();
            byte[] command = h.in.stream().filter(b -> has(b, "cccc")).findFirst().orElseThrow();
            p.clearReceived();
            h.writer.writeAndFlush(Unpooled.wrappedBuffer(swap(chat, "keep", "more"))).get();
            h.channel.eventLoop().submit(() -> h.reader.fireChannelRead(Unpooled.wrappedBuffer(swap(command, "cccc", "eeee")))).get();
            settle(p);
            assertEquals("more", lines(p).getFirst());
            assertEquals(List.of("dddd", "eeee"), got);
        }
    }

    /** packetevents(GrimAC 등)는 취소한 패킷의 바이트를 비운 채 흘린다 — 바닐라처럼 읽지 않고 넘긴다(전에는 빈 본문을 읽다 접속을 끊었다). */
    @Test
    void emptiedBodiesAreSkippedBothWays() throws Exception {
        Bytes h = listen();
        h.onWrite = b -> has(b, "drop") ? new byte[0] : b;
        h.onRead = b -> has(b, "dropme") ? new byte[0] : b;
        try (TestPlayer p = server.join("Empty")) {
            List<String> got = commands();
            settle(p);
            p.clearReceived();
            say(p, "drop");
            say(p, "keep");
            p.command("dropme");
            p.command("after");
            settle(p);
            assertEquals("keep", lines(p).getFirst());
            assertEquals(List.of("after"), got);
            assertTrue(p.isConnected());
        }
    }

    /** 버전을 바꾸는 플러그인은 서버가 보내는 것을 보는 그 자리에서 클라이언트 대신 답한다 — 답은 그 보내기가 끝난 다음에 읽힌다. */
    @Test
    void answersInjectedWhileTheServerIsWritingArriveAfterThatWrite() throws Exception {
        Bytes h = listen();
        List<String> order = new CopyOnWriteArrayList<>();
        try (TestPlayer p = server.join("Answer")) {
            settle(p);
            p.command("cccc");
            settle(p);
            byte[] command = h.in.stream().filter(b -> has(b, "cccc")).findFirst().orElseThrow();
            List<String> got = commands();
            h.onWrite = b -> {
                if (has(b, "asks")) {
                    order.add("write");
                    h.reader.fireChannelRead(Unpooled.wrappedBuffer(swap(command, "cccc", "dddd")));
                    order.add("written");
                }
                return b;
            };
            Furnace.server().packets().listen(org.domi.furnace.compat.paper.PipelineTapTestSupport.owner("Pt"), PacketTypes.Serverbound.CHAT_COMMAND,
                    EventPriority.LOWEST, e -> order.add("answer"));
            p.clearReceived();
            say(p, "asks");
            settle(p);
            assertEquals(List.of("write", "written", "answer"), order);
            assertEquals(List.of("dddd"), got);
            assertEquals("asks", lines(p).getFirst());
            assertTrue(p.isConnected());
        }
    }

    @Test
    void objectHandlersStillSeePacketsNextToByteHandlers() throws Exception {
        Bytes h = listen();
        try (TestPlayer p = server.join("Both")) {
            settle(p);
            List<Object> objects = new CopyOnWriteArrayList<>();
            h.channel.pipeline().addBefore("packet_handler", "objects", new ChannelDuplexHandler() {
                @Override
                public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
                    objects.add(msg);
                    super.write(ctx, msg, promise);
                }

                @Override
                public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
                    objects.add(msg);
                    super.channelRead(ctx, msg);
                }
            });
            List<String> got = commands();
            p.clearReceived();
            say(p, "twice?");
            connection("Both").send(new net.minecraft.network.protocol.game.ClientboundSystemChatPacket(net.minecraft.network.chat.Component.literal("zqown"), false));
            p.command("cccc");
            settle(p);
            assertEquals(List.of("twice?", "zqown"), lines(p).subList(0, 2));
            assertEquals(List.of("cccc"), got);
            assertEquals(1, h.seen(h.out, "twice?"));
            assertEquals(1, h.seen(h.out, "zqown"));
            assertEquals(1, h.seen(h.in, "cccc"));
            assertTrue(objects.stream().noneMatch(ByteBuf.class::isInstance), "객체 처리기에는 바이트가 가지 않는다");
            assertEquals(2, objects.stream().filter(net.minecraft.network.protocol.game.ClientboundSystemChatPacket.class::isInstance)
                    .map(o -> ((net.minecraft.network.protocol.game.ClientboundSystemChatPacket) o).content()).filter(json -> json.contains("twice?") || json.contains("zqown")).count(), () -> objects.toString());
            assertEquals(1, objects.stream().filter(net.minecraft.network.protocol.game.ServerboundChatCommandPacket.class::isInstance).count());
        }
    }

    /** 막 나간 플레이어에게 보낸 것은 바닐라처럼 조용히 버린다. */
    @Test
    void sendingToAClosedConnectionIsSilent() throws Exception {
        ChannelInitializeListenerHolder.addListener(KEY, ch -> ch.pipeline().addBefore("packet_handler", "objects", new ChannelDuplexHandler() {
            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception { super.write(ctx, msg, promise); }
        }));
        try (TestPlayer p = server.join("Gone")) {
            settle(p);
            var connection = ((org.bukkit.craftbukkit.entity.CraftPlayer) org.bukkit.Bukkit.getPlayer("Gone")).getHandle().connection.connection;
            // 채널을 프록시로 바꾸는 패킷 라이브러리가 있으면 닫힌 뒤에도 보내기가 파이프라인으로 간다(없을 때도 끊기는 순간과 겹치면 같은 길)
            var virtual = connection.channel;
            connection.channel = (io.netty.channel.Channel) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                    new Class<?>[]{io.netty.channel.Channel.class}, (self, method, args) -> method.invoke(virtual, args));
            virtual.close().sync();
            var loop = virtual.eventLoop();
            var logs = new ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>();
            var root = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
            logs.start();
            root.addAppender(logs);
            try {
                var emptied = new java.util.concurrent.CountDownLatch(1);
                loop.execute(() -> loop.execute(emptied::countDown));   // 닫힌 파이프라인 비우기가 끝날 때까지
                assertTrue(emptied.await(10, java.util.concurrent.TimeUnit.SECONDS));
                connection.send(new net.minecraft.network.protocol.game.ClientboundSetTimePacket(1, 1, true));
                var done = new java.util.concurrent.CountDownLatch(1);
                loop.execute(done::countDown);
                assertTrue(done.await(10, java.util.concurrent.TimeUnit.SECONDS));
            } finally {
                root.detachAppender(logs);
            }
            var lines = logs.list.stream().map(ch.qos.logback.classic.spi.ILoggingEvent::getFormattedMessage).toList();
            assertTrue(lines.stream().noneMatch(m -> m.contains("ClientboundSetTimePacket")), () -> String.join("\n", lines));
        }
    }

    /** 접속이 열릴 때 단 패킷 객체 처리기 — 아무도 ServerPlayer#connection 을 읽지 않아도 들어가는 첫 패킷들부터 본다
     * (login 은 API 에 종류가 없어 객체로 보여 주지 못한다 — 그다음부터). */
    @Test
    void objectHandlersAddedAtTheOpeningSeeThePacketsOfEntering() throws Exception {
        List<Object> objects = new CopyOnWriteArrayList<>();
        ChannelInitializeListenerHolder.addListener(KEY, ch -> ch.pipeline().addBefore("packet_handler", "objects", new ChannelDuplexHandler() {
            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
                objects.add(msg);
                super.write(ctx, msg, promise);
            }
        }));
        try (TestPlayer p = server.join("Early")) {
            settle(p);
            // 게임 전 로그인 단계의 패킷은 LoginStageShellTest 가 본다
            // 바닐라 placeNewPlayer 순서: (login) 켜진 기능 → 서버 이름 → 난이도
            assertEquals(List.of("ClientboundUpdateEnabledFeaturesPacket", "ClientboundCustomPayloadPacket", "ClientboundChangeDifficultyPacket"),
                    objects.stream().limit(3).map(o -> o.getClass().getSimpleName()).toList());
            assertTrue(p.isConnected());
        }
    }

    @Test
    void aFailureCanBeSwallowedByThePluginOrEndsTheConnectionLikeVanilla() throws Exception {
        Bytes h = listen();
        h.onWrite = b -> {
            if (has(b, "zqboom")) throw new IllegalStateException("handler bug");
            return b;
        };
        try (TestPlayer p = server.join("Fail")) {
            settle(p);
            p.clearReceived();
            h.swallow = true;
            say(p, "zqboom");
            say(p, "next");
            settle(p);
            assertEquals(List.of("next"), lines(p));
            assertEquals(1, h.errors.size());
            assertTrue(p.isConnected());

            h.swallow = false;
            say(p, "zqboom");
            for (int i = 0; i < 100 && p.isConnected(); i++) Thread.sleep(20);
            assertFalse(p.isConnected(), "아무도 삼키지 않은 오류는 바닐라처럼 접속을 끊는다");
        }
    }

    @Test
    void closingThePluginsChannelClosesTheConnection() throws Exception {
        Bytes h = listen();
        try (TestPlayer p = server.join("Close")) {
            settle(p);
            h.channel.close();
            for (int i = 0; i < 100 && p.isConnected(); i++) Thread.sleep(20);
            assertFalse(p.isConnected());
            assertFalse(h.channel.isActive());
        }
    }

    // ------------------------------------------------------------------ 서버 소켓 채널에 끼어드는 길

    private static Channel listening() throws Exception {
        Object conn = MinecraftServer.getServer().getConnection();
        for (Field f : conn.getClass().getDeclaredFields()) {
            if (!List.class.isAssignableFrom(f.getType()) || !f.getGenericType().getTypeName().contains(ChannelFuture.class.getName())) continue;
            f.setAccessible(true);
            return ((ChannelFuture) ((List<?>) f.get(conn)).getFirst()).channel();
        }
        throw new AssertionError("ServerConnectionListener.channels");
    }

    /** 새 접속 채널이 바닐라 처리기를 다 단 뒤 한 번 부르는 처리기. */
    private static ChannelHandler afterRegistered(Consumer<Channel> then) {
        return new ChannelInboundHandlerAdapter() {
            @Override
            public void channelRegistered(ChannelHandlerContext ctx) throws Exception {
                ctx.fireChannelRegistered();
                then.accept(ctx.channel());
                ctx.pipeline().remove(this);
            }
        };
    }

    @Test
    void aHandlerOnTheListeningChannelReachesNewConnections() throws Exception {
        Bytes h = new Bytes();
        Channel listening = listening();
        listening.pipeline().addFirst("t_accept", new ChannelInboundHandlerAdapter() {
            @Override
            public void channelRead(ChannelHandlerContext ctx, Object msg) {
                ((Channel) msg).pipeline().addLast("t_init", afterRegistered(ch -> { if (ch.pipeline().get("decoder") != null) h.addTo(ch); }));
                ctx.fireChannelRead(msg);
                Channel ch = (Channel) msg;
                if (h.channel == null) h.addTo(ch);
            }
        });
        undo = () -> listening.pipeline().remove("t_accept");
        try (TestPlayer p = server.join("Accept")) {
            settle(p);
            assertEquals(0, h.in.getFirst()[0], "핸드셰이크부터");
            assertEquals(1, h.seen(List.of(h.in.get(1)), "Accept"));
        }
        undo.run();
        undo = () -> { };
        try (TestPlayer p = server.join("Accept2")) {
            assertNull(real(p).pipeline().get(WireLink.NAME));
        }
    }

    @Test
    void theAcceptorsChildHandlerCanBeReplaced() throws Exception {
        Bytes h = new Bytes();
        ChannelHandler acceptor = listening().pipeline().first();
        assertNotNull(listening().pipeline().get("ServerBootstrap$ServerBootstrapAcceptor#0"));
        Field f = acceptor.getClass().getDeclaredField("childHandler");
        f.setAccessible(true);
        Object original = f.get(acceptor);
        java.lang.reflect.Method init = ChannelInitializer.class.getDeclaredMethod("initChannel", Channel.class);
        init.setAccessible(true);
        f.set(acceptor, new ChannelInitializer<Channel>() {
            @Override
            protected void initChannel(Channel ch) throws Exception {
                init.invoke(original, ch);
                h.addTo(ch);
            }
        });
        undo = () -> {
            try {
                f.set(acceptor, original);
            } catch (IllegalAccessException e) {
                throw new AssertionError(e);
            }
        };
        try (TestPlayer p = server.join("Child")) {
            settle(p);
            assertEquals(1, h.seen(List.of(h.in.get(1)), "Child"));
            assertTrue(p.isConnected());
        }
    }

    // ------------------------------------------------------------------ 압축

    @Test
    void sharedCompressedFramesGoOutAsTheyAreUnlessChanged() throws Exception {
        Bytes h = listen();
        List<Object> socket = new CopyOnWriteArrayList<>();
        EmbeddedChannel real = new EmbeddedChannel();
        real.pipeline().addLast(new ChannelDuplexHandler() {
            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
                socket.add(msg);
                promise.setSuccess();
            }
        });
        real.pipeline().addLast(Internals.PACKET_BYTES_BEFORE, new ChannelDuplexHandler());
        ServerChannels.opened(real);
        assertNotNull(real.pipeline().get(WireLink.NAME));

        var frame = new org.domi.furnace.server.net.io.CompressionEncoder.Precompressed(Unpooled.EMPTY_BUFFER, 300, new byte[] {1, 2, 3});
        assertTrue(real.pipeline().writeAndFlush(frame).isSuccess());
        assertEquals(1, h.out.size());
        org.junit.jupiter.api.Assertions.assertArrayEquals(new byte[] {(byte) 0xAC, 0x02, 1, 2, 3}, h.out.getFirst(), "풀린 본문을 본다");
        assertSame(frame, socket.getFirst(), "바꾸지 않으면 이미 압축한 것을 그대로 보낸다");

        h.onWrite = b -> new byte[] {5, 6};
        real.pipeline().writeAndFlush(frame);
        assertEquals(Unpooled.wrappedBuffer(new byte[] {5, 6}), socket.get(1));

        assertNull(h.channel.pipeline().get("compress"));
        ServerChannels.HOOK.compressed(real);
        assertEquals(List.of(ConnectionEvent.COMPRESSION_THRESHOLD_SET), h.events);
        List<String> names = h.channel.pipeline().names();
        assertEquals(names.indexOf("splitter") + 1, names.indexOf("decompress"));
        assertEquals(names.indexOf("prepender") + 1, names.indexOf("compress"));
        real.finishAndReleaseAll();
    }
}
