// N1: 구성 단계에서 플러그인이 리소스 팩·쿠키·전송을 주고받는 API(PlayerConnection)와 연결이 끊길 때의 정리, 끊긴 이유(QuitReason).
// 실제 소켓으로 AsyncPlayerConfigureEvent(가상 스레드)에서 Future 를 기다리게 하고, 클라이언트가 답하는 순서를 확인한다.
package org.domi.furnace.server.net;

import org.domi.furnace.server.net.protocol.PacketIds;
import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.event.player.AsyncPlayerConfigureEvent;
import org.domi.furnace.api.event.player.PlayerQuitEvent;
import org.domi.furnace.api.net.ConnectionClosedException;
import org.domi.furnace.api.net.PlayerConnection;
import org.domi.furnace.api.net.QuitReason;
import org.domi.furnace.api.net.ResourcePack;
import org.domi.furnace.api.net.ResourcePackStatus;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.plugin.PluginContext;
import org.domi.furnace.api.plugin.PluginDescription;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.play.LoginPlay;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConnectionStateApiTest {

    private static final UUID PACK = new UUID(7, 8);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private NetworkServer server;
    private int port;
    private final FurnacePlugin plugin = new FurnacePlugin() {};

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        core.world().startTicking();
        var host = core.plugins();
        plugin.init(new PluginContext() {
            final PluginDescription d = new PluginDescription("csa", "1", "x", "", List.of(), null, null, List.of(), List.of(), List.of(),
                    null, java.util.Map.of(), List.of(), null);
            public PluginDescription description() { return d; }
            public org.domi.furnace.api.Furnace server() { return host; }
            public java.util.logging.Logger logger() { return java.util.logging.Logger.getLogger("csa"); }
            public Path configFolder() { return tmp.resolve("csa"); }
            public Path dataFolder() { return tmp.resolve("csa"); }
            public Path file() { return tmp.resolve("csa.jar"); }
            public ClassLoader classLoader() { return getClass().getClassLoader(); }
            public org.domi.furnace.api.registry.PluginRegistries registries() { return null; }
        });
        plugin.setEnabled(true);
        ServerLoginContext login = new ServerLoginContext(false, false, true, false, false, true, 20, "t",
                null, null, core.lists(), null, null).core(core);
        server = new NetworkServer(0, -1, login, sched, core.world(), new EntityIdAllocator());
        port = server.start();
    }

    @AfterEach
    void tearDown() throws Exception {
        core.plugins().eventsImpl().unregisterAll(plugin);
        if (server != null) server.stop();
        core.plugins().close();
        sched.close();
        TestServers.drainIoPools();
    }

    private <E extends Event> void on(Class<E> type, Consumer<? super E> h) {
        core.plugins().eventsImpl().subscribe(plugin, type, h);
    }

    /** 핸드셰이크 → 로그인 시작까지(AsyncPlayerConfigureEvent 가 불리는 지점). */
    private void toConfigure(TestClient c, String name) throws Exception {
        c.write(PacketIds.HANDSHAKE_SERVERBOUND_INTENTION, b -> { Types.writeVarInt(b, org.domi.furnace.api.GameVersion.PROTOCOL); Types.writeString(b, "localhost"); b.writeShort(25565); Types.writeVarInt(b, 2); });
        c.write(PacketIds.LOGIN_SERVERBOUND_HELLO, b -> { Types.writeString(b, name); b.writeBoolean(true); Types.writeUuid(b, new UUID(0, 0)); });
    }

    private static void toPlay(TestClient c) throws Exception {
        c.await(PacketIds.LOGIN_CLIENTBOUND_GAME_PROFILE);
        c.await(LoginPlay.ID);
    }

    private PlayerConnection connection(String name) throws InterruptedException {
        return core.plugins().player(awaitPlayer(name)).connection();
    }

    /** 이 판의 응답에는 팩 번호가 없다 — 보낸 순서대로 짝짓는다. */
    private static void packResponse(TestClient c, int action) throws Exception {
        c.write(PacketIds.PLAY_SERVERBOUND_RESOURCE_PACK, b -> Types.writeVarInt(b, action));
    }

    private Player awaitPlayer(String name) throws InterruptedException {
        for (int i = 0; i < 1500 && core.playerByName(name) == null; i++) Thread.sleep(20);   // 부하 러너에서 접속 처리가 10초를 넘긴 적이 있어 30초까지
        Player p = core.playerByName(name);
        assertNotNull(p, "접속 처리 완료: " + name);
        return p;
    }

    /** 플러그인 스레드가 값을 넣을 때까지 기다린다. */
    private static <T> T awaitValue(AtomicReference<T> ref) throws InterruptedException {
        for (int i = 0; i < 500 && ref.get() == null; i++) Thread.sleep(20);
        return ref.get();
    }

    private static boolean contains(ByteBuf body, String text) {
        byte[] rest = new byte[body.readableBytes()];
        body.duplicate().readBytes(rest);
        return new String(rest, StandardCharsets.UTF_8).contains(text);
    }

    // ---------------------------------------------------------------- 리소스 팩

    @Test
    void pluginPackFutureEndsWithTheTerminalResponse() throws Exception {
        try (TestClient c = TestClient.open(port)) {
            toConfigure(c, "Packer");
            toPlay(c);
            var f = connection("Packer").sendResourcePack(new ResourcePack(PACK, "https://example.invalid/a.zip", "", false, Text.text("hello")));
            ByteBuf push = c.await(PacketIds.PLAY_CLIENTBOUND_RESOURCE_PACK);
            assertEquals("https://example.invalid/a.zip", Types.readString(push, 32767));
            packResponse(c, 3);                            // ACCEPTED — 중간 상태
            Thread.sleep(300);
            assertFalse(f.isDone(), "중간 상태에서는 Future 가 끝나지 않는다");
            packResponse(c, 0);                            // SUCCESSFULLY_LOADED
            assertEquals(ResourcePackStatus.SUCCESSFULLY_LOADED, f.get(5, TimeUnit.SECONDS));
        }
    }

    /** 응답에 번호가 없으므로 보낸 순서대로 짝짓는다. */
    @Test
    void responsesAreMatchedToPacksInSendOrder() throws Exception {
        try (TestClient c = TestClient.open(port)) {
            toConfigure(c, "Two");
            toPlay(c);
            PlayerConnection conn = connection("Two");
            var first = conn.sendResourcePack(new ResourcePack(PACK, "https://example.invalid/a.zip", "", false));
            var second = conn.sendResourcePack(new ResourcePack(new UUID(9, 9), "https://example.invalid/b.zip", "", false));
            c.await(PacketIds.PLAY_CLIENTBOUND_RESOURCE_PACK);
            c.await(PacketIds.PLAY_CLIENTBOUND_RESOURCE_PACK);
            packResponse(c, 1);
            assertEquals(ResourcePackStatus.DECLINED, first.get(5, TimeUnit.SECONDS));
            assertFalse(second.isDone());
            packResponse(c, 0);
            assertEquals(ResourcePackStatus.SUCCESSFULLY_LOADED, second.get(5, TimeUnit.SECONDS));
        }
    }

    /** 로그인 단계에는 팩 패킷이 없다. */
    @Test
    void packBeforePlayIsRefused() throws Exception {
        AtomicReference<Throwable> error = new AtomicReference<>();
        on(AsyncPlayerConfigureEvent.class, e -> {
            try {
                e.connection().sendResourcePack(new ResourcePack(PACK, "https://example.invalid/a.zip", "", false)).get(10, TimeUnit.SECONDS);
            } catch (Exception ex) {
                error.set(ex.getCause());
            }
        });
        try (TestClient c = TestClient.open(port)) {
            toConfigure(c, "Hasty");
            toPlay(c);
        }
        assertInstanceOf(IllegalStateException.class, error.get());
    }

    @Test
    void declinedRequiredPluginPackKicksButOptionalDoesNot() throws Exception {
        try (TestClient c = TestClient.open(port)) {
            toConfigure(c, "Strict");
            toPlay(c);
            var f = connection("Strict").sendResourcePack(new ResourcePack(PACK, "https://example.invalid/a.zip", "", true));
            c.await(PacketIds.PLAY_CLIENTBOUND_RESOURCE_PACK);
            packResponse(c, 1);                            // DECLINED
            assertNotNull(c.await(PacketIds.PLAY_CLIENTBOUND_DISCONNECT, b -> contains(b, "requiredTexturePrompt")));
            assertEquals(ResourcePackStatus.DECLINED, f.get(5, TimeUnit.SECONDS));
        }
        try (TestClient c = TestClient.open(port)) {   // 필수가 아니면 거절해도 남는다
            toConfigure(c, "Relaxed");
            toPlay(c);
            PlayerConnection conn = connection("Relaxed");
            var f = conn.sendResourcePack(new ResourcePack(PACK, "https://example.invalid/a.zip", "", false));
            c.await(PacketIds.PLAY_CLIENTBOUND_RESOURCE_PACK);
            packResponse(c, 1);
            assertEquals(ResourcePackStatus.DECLINED, f.get(5, TimeUnit.SECONDS));
            Thread.sleep(200);
            assertTrue(conn.isConnected());
        }
    }

    /** 이 판에 없는 것(팩 빼기·쿠키·서버 옮기기)은 "이 판에서는 안 됨"으로 답한다. */
    @Test
    void missingFeaturesSaySo() throws Exception {
        try (TestClient c = TestClient.open(port)) {
            toConfigure(c, "Asker");
            toPlay(c);
            PlayerConnection conn = connection("Asker");
            assertThrows(UnsupportedOperationException.class, () -> conn.removeResourcePack(PACK));
            assertThrows(UnsupportedOperationException.class, conn::removeAllResourcePacks);
            assertThrows(UnsupportedOperationException.class, () -> conn.storeCookie("test:x", new byte[1]));
            assertThrows(UnsupportedOperationException.class, () -> conn.transfer("example.org", 25566));
            var e = assertThrows(ExecutionException.class, () -> conn.requestCookie("test:x").get(5, TimeUnit.SECONDS));
            assertInstanceOf(UnsupportedOperationException.class, e.getCause());
            assertTrue(conn.isConnected());
        }
    }

    // ---------------------------------------------------------------- 끊김 정리(스레드가 매달리지 않는다)

    @Test
    void disconnectReleasesWaitingFutureAndBlockedHandler() throws Exception {
        AtomicReference<Throwable> futureError = new AtomicReference<>();
        CountDownLatch futureHandler = new CountDownLatch(1);
        CountDownLatch sleeperInterrupted = new CountDownLatch(1);
        List<String> seen = new java.util.concurrent.CopyOnWriteArrayList<>();
        on(AsyncPlayerConfigureEvent.class, e -> {
            // 핸들러 하나가 로그인 질의 응답을 기다리고(Future 가 예외로 끝남), 다음 핸들러는 그냥 오래 잔다(인터럽트로 깨어난다)
            try {
                e.connection().loginQuery("test:never", new byte[0]).get();
            } catch (ExecutionException ex) {
                futureError.set(ex.getCause());
            } catch (InterruptedException ex) {
                futureError.set(ex);
            } finally {
                futureHandler.countDown();
            }
        });
        on(AsyncPlayerConfigureEvent.class, e -> {
            seen.add("second");
            try {
                Thread.sleep(60_000);
            } catch (InterruptedException ex) {
                sleeperInterrupted.countDown();
            }
        });
        try (TestClient c = TestClient.open(port)) {
            toConfigure(c, "Quitter");
            c.await(PacketIds.LOGIN_CLIENTBOUND_CUSTOM_QUERY);   // 질의가 나갔다 — 기다리는 중
        }                                                 // 클라이언트가 끊는다
        assertTrue(futureHandler.await(10, TimeUnit.SECONDS), "끊기면 기다리던 처리기가 풀려난다");
        assertInstanceOf(ConnectionClosedException.class, futureError.get());
        // 첫 처리기가 끝난 뒤 둘째 처리기가 돌 수도(이미 끊긴 뒤라 건너뛸 수도) 있다 — 돌았다면 인터럽트로 깨어나야 한다
        if (!seen.isEmpty()) assertTrue(sleeperInterrupted.await(10, TimeUnit.SECONDS), "잠자던 처리기가 인터럽트로 깨어난다");
    }

    @Test
    void blockedHandlerWokenByDisconnect() throws Exception {
        CountDownLatch woke = new CountDownLatch(1);
        CountDownLatch started = new CountDownLatch(1);
        on(AsyncPlayerConfigureEvent.class, e -> {
            started.countDown();
            try {
                Thread.sleep(60_000);
            } catch (InterruptedException ex) {
                woke.countDown();
            }
        });
        try (TestClient c = TestClient.open(port)) {
            toConfigure(c, "Sleeper");
            assertTrue(started.await(10, TimeUnit.SECONDS));
        }
        assertTrue(woke.await(10, TimeUnit.SECONDS), "연결이 끊긴 뒤에도 안 돌아오는 구성 처리기는 인터럽트로 풀려난다");
    }

    // ---------------------------------------------------------------- 끊긴 이유

    private final ConcurrentHashMap<String, QuitReason> quits = new ConcurrentHashMap<>();

    private QuitReason awaitQuit(String name) throws InterruptedException {
        for (int i = 0; i < 500 && !quits.containsKey(name); i++) Thread.sleep(20);
        return quits.get(name);
    }

    @Test
    void quitReasonForClientLeaving() throws Exception {
        on(PlayerQuitEvent.class, e -> quits.put(e.player().name(), e.reason()));
        PlayerConnection conn;
        try (TestClient c = TestClient.open(port)) {
            toConfigure(c, "Leaver");
            toPlay(c);
            conn = core.plugins().player(awaitPlayer("Leaver")).connection();
            assertNull(conn.quitReason(), "접속 중에는 null");
        }
        assertEquals(QuitReason.DISCONNECTED, awaitQuit("Leaver"));
        assertEquals(QuitReason.DISCONNECTED, conn.quitReason());
    }

    @Test
    void quitReasonForKick() throws Exception {
        on(PlayerQuitEvent.class, e -> quits.put(e.player().name(), e.reason()));
        try (TestClient c = TestClient.open(port)) {
            toConfigure(c, "Kicked");
            toPlay(c);
            core.plugins().player(awaitPlayer("Kicked")).kick(Text.text("bye"));
            assertEquals(QuitReason.KICKED, awaitQuit("Kicked"));
        }
    }

    @Test
    void quitReasonForProtocolViolation() throws Exception {
        on(PlayerQuitEvent.class, e -> quits.put(e.player().name(), e.reason()));
        try (TestClient c = TestClient.open(port)) {
            toConfigure(c, "Broken");
            toPlay(c);
            awaitPlayer("Broken");
            c.write(PacketIds.PLAY_SERVERBOUND_EDIT_BOOK, b -> { Types.writeVarInt(b, 0); Types.writeVarInt(b, 500); });   // edit_book 쪽 수가 범위 밖 → 프로토콜 오류
            assertEquals(QuitReason.ERRONEOUS_STATE, awaitQuit("Broken"));
        }
    }

    @Test
    void quitReasonBeforePlayIsOnTheConnection() throws Exception {
        AtomicReference<PlayerConnection> conn = new AtomicReference<>();
        on(AsyncPlayerConfigureEvent.class, e -> conn.set(e.connection()));
        try (TestClient c = TestClient.open(port)) {
            toConfigure(c, "Early");
            for (int i = 0; i < 500 && conn.get() == null; i++) Thread.sleep(20);
            assertNotNull(conn.get());
        }                                                 // 플레이에 들어가기 전에 나감 — PlayerQuitEvent 는 없지만 이유는 남는다
        for (int i = 0; i < 500 && conn.get().isConnected(); i++) Thread.sleep(20);
        assertEquals(QuitReason.DISCONNECTED, conn.get().quitReason());
    }

    // 소켓 없이 처리기 하나만 세워서 끊김 원인별 이유를 확인한다(읽기 타임아웃·서버 종료·잘못된 프레임).
    private static ConnectionHandler handler(io.netty.channel.embedded.EmbeddedChannel[] out) {
        var ch = new org.domi.furnace.server.ConcurrentEmbeddedChannel();
        ch.pipeline().addLast("frameDecoder", new org.domi.furnace.server.net.io.FrameDecoder());
        var h = new ConnectionHandler("t", -1, null, null, null);
        ch.pipeline().addLast("handler", h);
        out[0] = ch;
        return h;
    }

    @Test
    void quitReasonForReadTimeout() {
        var ch = new io.netty.channel.embedded.EmbeddedChannel[1];
        var h = handler(ch);
        ch[0].pipeline().fireExceptionCaught(io.netty.handler.timeout.ReadTimeoutException.INSTANCE);
        ch[0].runPendingTasks();
        assertEquals(QuitReason.TIMED_OUT, h.quitReasonOrNull());
        ch[0].finishAndReleaseAll();
    }

    @Test
    void quitReasonForServerShutdown() {
        var ch = new io.netty.channel.embedded.EmbeddedChannel[1];
        var h = handler(ch);
        ch[0].writeInbound(handshakeFrame());           // ctx 가 잡히려면 패킷이 한 번 지나가야 한다
        h.kickForShutdown();
        ch[0].runPendingTasks();
        assertEquals(QuitReason.SERVER_SHUTDOWN, h.quitReasonOrNull());
        ch[0].finishAndReleaseAll();
    }

    @Test
    void quitReasonForOversizedFrame() {
        var ch = new io.netty.channel.embedded.EmbeddedChannel[1];
        var h = handler(ch);
        ch[0].pipeline().fireExceptionCaught(new IllegalStateException("bad"));
        ch[0].runPendingTasks();
        assertEquals(QuitReason.ERRONEOUS_STATE, h.quitReasonOrNull());
        ch[0].finishAndReleaseAll();
    }

    private static ByteBuf handshakeFrame() {
        ByteBuf body = io.netty.buffer.Unpooled.buffer();
        Types.writeVarInt(body, PacketIds.HANDSHAKE_SERVERBOUND_INTENTION);
        Types.writeVarInt(body, org.domi.furnace.api.GameVersion.PROTOCOL);
        Types.writeString(body, "localhost");
        body.writeShort(25565);
        Types.writeVarInt(body, 1);
        ByteBuf frame = io.netty.buffer.Unpooled.buffer();
        Types.writeVarInt(frame, body.readableBytes());
        frame.writeBytes(body);
        return frame;
    }
}
