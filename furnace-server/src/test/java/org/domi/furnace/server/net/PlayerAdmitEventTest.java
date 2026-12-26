// PlayerAdmitEvent(실제 소켓): 로그인 단계(압축·로그인 성공 전)에 전역 스레드에서 플레이어 객체를 주고, 그 객체로 끝까지 들어오는지. 검사 결과를 보고 바꾸기,
// 거부의 로그인 단계 끊기, 같은 계정의 옛 접속 먼저 내보내기, 쿠키 기다리기, 월드에 들어오기 전에 끊긴 접속 치우기.
package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.event.player.PlayerAdmitEvent;
import org.domi.furnace.api.event.player.PlayerConnectionCloseEvent;
import org.domi.furnace.api.event.player.PlayerCreateEvent;
import org.domi.furnace.api.event.player.PlayerJoinEvent;
import org.domi.furnace.api.event.player.PlayerLoginEvent;
import org.domi.furnace.api.event.player.PlayerQuitEvent;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.server.net.protocol.play.LoginPlay;
import org.domi.furnace.server.net.protocol.play.SystemChat;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayerAdmitEventTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private NetworkServer server;
    private int port;
    private final FurnacePlugin plugin = new FurnacePlugin() {};

    private void start(int maxPlayers) throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        core.world().startTicking();
        org.domi.furnace.server.TestPluginContexts.init(plugin, core.plugins(), "admit", tmp);
        plugin.setEnabled(true);
        ServerLoginContext login = new ServerLoginContext(false, false, true, false, false, true, maxPlayers, "t",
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

    private <E extends Event> void on(Class<E> type, Consumer<? super E> h) { core.plugins().eventsImpl().subscribe(plugin, type, h); }

    private TestClient hello(String name) throws Exception {
        TestClient c = TestClient.open(port);
        c.write(PacketIds.HANDSHAKE_SERVERBOUND_INTENTION, b -> { Types.writeVarInt(b, org.domi.furnace.api.GameVersion.PROTOCOL); Types.writeString(b, "localhost"); b.writeShort(port); Types.writeVarInt(b, 2); });
        c.write(PacketIds.LOGIN_SERVERBOUND_HELLO, b -> { Types.writeString(b, name); b.writeBoolean(true); Types.writeUuid(b, new UUID(0, 0)); });
        return c;
    }

    private static void enter(TestClient c) throws Exception {
        c.await(PacketIds.LOGIN_CLIENTBOUND_GAME_PROFILE);
        c.await(LoginPlay.ID);
    }

    private static void until(java.util.function.BooleanSupplier ok, String what) throws Exception {
        for (int i = 0; i < 500 && !ok.getAsBoolean(); i++) Thread.sleep(20);
        assertTrue(ok.getAsBoolean(), what);
    }

    @Test
    void theSamePlayerGoesFromTheLoginCheckIntoTheWorld() throws Exception {
        start(20);
        List<Object> players = new CopyOnWriteArrayList<>();
        List<String> log = new CopyOnWriteArrayList<>();
        CompletableFuture<Void> release = new CompletableFuture<>();
        on(PlayerAdmitEvent.class, e -> {
            players.add(e.player());
            log.add("admit:" + e.player().name() + ":" + e.result() + ":" + org.domi.furnace.server.sched.GlobalThread.isGlobalThread() + ":" + (e.player().connection() == e.connection()));
            e.player().sendMessage(Text.text("sent at login"));
            release.orTimeout(10, TimeUnit.SECONDS).join();   // 이 사이 클라이언트가 받은 것이 없어야 한다
        });
        on(PlayerCreateEvent.class, e -> { players.add(e.player()); log.add("create"); });
        on(PlayerJoinEvent.class, e -> { players.add(e.player()); log.add("join"); });
        try (TestClient c = hello("Alex")) {
            until(() -> !log.isEmpty(), "로그인 검사 뒤에 불린다");
            assertNull(c.poll(200), "로그인 성공 패킷은 이벤트가 끝난 뒤에 나간다");
            assertNull(core.playerByName("Alex"), "아직 접속자가 아니다");
            release.complete(null);
            enter(c);
            c.await(SystemChat.ID, b -> b.toString(StandardCharsets.UTF_8).contains("sent at login"));
            until(() -> log.size() >= 3, "접속 이벤트가 불린다");   // 채팅이 먼저 닿을 수 있다
        }
        assertEquals(List.of("admit:Alex:ALLOWED:true:true", "create", "join"), log);
        assertSame(players.get(0), players.get(1));
        assertSame(players.get(0), players.get(2));
    }

    @Test
    void aPluginMayLetAPlayerIntoAFullServerOrTurnAnyoneAway() throws Exception {
        start(0);
        List<Object> seen = new CopyOnWriteArrayList<>();
        on(PlayerAdmitEvent.class, e -> {
            seen.add(e.result());
            if (e.player().name().equals("Vip")) e.allow();
            if (e.player().name().equals("Nope")) e.disallow(PlayerLoginEvent.Result.KICK_OTHER, Text.text("not today"));
        });
        on(PlayerQuitEvent.class, e -> seen.add("quit"));
        try (TestClient c = hello("Guest")) {
            assertTrue(Types.readString(c.await(PacketIds.LOGIN_CLIENTBOUND_LOGIN_DISCONNECT), 262144).contains("multiplayer.disconnect.server_full"));
        }
        try (TestClient c = hello("Nope")) {
            assertTrue(Types.readString(c.await(PacketIds.LOGIN_CLIENTBOUND_LOGIN_DISCONNECT), 262144).contains("not today"), "로그인 단계의 끊기 패킷으로 알린다");
        }
        try (TestClient c = hello("Vip")) {
            enter(c);
            assertEquals(List.of(PlayerLoginEvent.Result.KICK_FULL, PlayerLoginEvent.Result.KICK_FULL, PlayerLoginEvent.Result.KICK_FULL), seen);
        }
    }

    @Test
    void theOldSessionLeavesBeforeTheNewPlayerIsMade() throws Exception {
        start(20);
        List<String> log = new CopyOnWriteArrayList<>();
        on(PlayerAdmitEvent.class, e -> log.add("admit"));
        on(PlayerJoinEvent.class, e -> log.add("join"));
        on(PlayerQuitEvent.class, e -> log.add("quit"));
        try (TestClient old = hello("Alex")) {
            enter(old);
            until(() -> core.playerByName("Alex") != null, "첫 접속");
            try (TestClient c = hello("Alex")) {
                enter(c);
                until(() -> log.size() == 5, "둘째 접속: " + log);
                assertEquals(List.of("admit", "join", "quit", "admit", "join"), log);
            }
        }
    }

    @Test
    void loginWaitsForTheCookiesAskedForInTheEvent() throws Exception {
        start(20);
        CompletableFuture<byte[]> got = new CompletableFuture<>();
        on(PlayerAdmitEvent.class, e -> e.connection().requestCookie("test:token").thenAccept(got::complete));
        try (TestClient c = hello("Alex")) {
            assertEquals("test:token", Types.readString(c.await(PacketIds.PLAY_CLIENTBOUND_BLOCK_CHANGED_ACK), 32767));
            assertNull(c.poll(200), "쿠키가 올 때까지 로그인을 잇지 않는다");
            c.write(PacketIds.PLAY_SERVERBOUND_CHAT_COMMAND, b -> { Types.writeString(b, "test:token"); b.writeBoolean(true); Types.writeVarInt(b, 2); b.writeBytes(new byte[] {7, 8}); });
            enter(c);
        }
        assertArrayEquals(new byte[] {7, 8}, got.get(10, TimeUnit.SECONDS));
    }

    @Test
    void aCookieNobodyAskedForStillEndsTheLogin() throws Exception {
        start(20);
        CompletableFuture<Void> release = new CompletableFuture<>();
        on(PlayerAdmitEvent.class, e -> release.orTimeout(10, TimeUnit.SECONDS).join());
        try (TestClient c = hello("Alex")) {
            c.write(PacketIds.PLAY_SERVERBOUND_CHAT_COMMAND, b -> { Types.writeString(b, "test:token"); b.writeBoolean(false); });
            release.complete(null);
            ByteBuf f = c.await(PacketIds.LOGIN_CLIENTBOUND_LOGIN_DISCONNECT);
            assertTrue(Types.readString(f, 262144).contains("unexpected_query_response"));
        }
    }

    @Test
    void aConnectionLostBeforeEnteringLeavesNoPlayerBehind() throws Exception {
        start(20);
        List<org.domi.furnace.api.entity.Player> players = new CopyOnWriteArrayList<>();
        List<String> log = new CopyOnWriteArrayList<>();
        on(PlayerAdmitEvent.class, e -> players.add(e.player()));
        on(PlayerQuitEvent.class, e -> log.add("quit"));
        on(PlayerConnectionCloseEvent.class, e -> log.add("close:" + e.joined() + ":" + players.get(0).isOnline()));
        try (TestClient c = hello("Alex")) {
            c.await(PacketIds.LOGIN_CLIENTBOUND_GAME_PROFILE);
        }
        until(() -> !log.isEmpty(), "끊김 이벤트");
        assertEquals(List.of("close:false:false"), log);
    }
}
