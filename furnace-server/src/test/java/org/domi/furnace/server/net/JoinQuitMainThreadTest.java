// 접속·퇴장 이벤트가 전역("주") 스레드에서 Paper 순서로 돌고, 그동안 네트워크 스레드가 막히지 않으며, 도중에 끊기거나 서버가 멈춰도 저장이 남는지.
package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.event.inventory.InventoryCloseEvent;
import org.domi.furnace.api.event.player.PlayerConnectionCloseEvent;
import org.domi.furnace.api.event.player.PlayerCreateEvent;
import org.domi.furnace.api.event.player.PlayerJoinEvent;
import org.domi.furnace.api.event.player.PlayerQuitEvent;
import org.domi.furnace.api.event.player.PlayerSpawnLocationEvent;
import org.domi.furnace.api.menu.BlockMenu;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.entity.EntityIdAllocator;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerData;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.play.SyncPlayerPosition;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.sched.GlobalThread;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Timeout(60)
class JoinQuitMainThreadTest {

    private static final int SYSTEM_CHAT = org.domi.furnace.server.net.protocol.play.SystemChat.ID;
    private static final int PONG = org.domi.furnace.server.net.protocol.play.PlayPongResponse.ID;

    /** 퇴장 처리기가 옮기는 자리 — 저장에 남는지로 "이벤트 뒤에 저장"을 본다. */
    private static final Location DEST = new Location("minecraft:overworld", 40.5, -50, 44.5, 90f, 10f);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private NetworkServer server;
    private int port;
    private final FurnacePlugin plugin = new FurnacePlugin() {};
    private final List<String> log = new CopyOnWriteArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        core.world().startTicking();
        org.domi.furnace.server.TestPluginContexts.init(plugin, core.plugins(), "jqm", tmp);
        plugin.setEnabled(true);
        ServerLoginContext login = new ServerLoginContext(false, false, false, true, false, false, true, 20, "t",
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

    private <E extends Event> void on(Class<E> type, Consumer<E> h) {
        core.plugins().eventsImpl().subscribe(plugin, type, e -> {
            log.add(type.getSimpleName() + (GlobalThread.isGlobalThread() ? "" : " on " + Thread.currentThread().getName()));
            h.accept(e);
        });
    }

    private static void until(BooleanSupplier c, String what) throws InterruptedException {
        for (int i = 0; i < 1000 && !c.getAsBoolean(); i++) Thread.sleep(10);
        assertTrue(c.getAsBoolean(), what);
    }

    private Player online(TestClient c) throws InterruptedException {
        until(() -> core.playerByUuid(c.uuid) != null && core.playerByUuid(c.uuid).ownerRegion != null, "월드에 들어온다");
        return core.playerByUuid(c.uuid);
    }

    private static void ping(TestClient c, long v) throws Exception {
        c.write(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_PING_REQUEST, b -> b.writeLong(v));
    }

    private static List<Integer> drain(TestClient c, long millis) throws Exception {
        List<Integer> ids = new ArrayList<>();
        long end = System.nanoTime() + millis * 1_000_000L;
        while (System.nanoTime() < end) {
            ByteBuf f = c.poll(50);
            if (f != null) ids.add(Types.readVarInt(f));
        }
        return ids;
    }

    /** 순서: 접속 세 이벤트 → (퇴장) 창 닫기 → 퇴장 → 연결 닫힘, 모두 전역 스레드. 퇴장 처리기가 옮긴 자리가 저장되고, 그때는 아직 접속자다. */
    @Test
    void eventsRunOnTheGlobalThreadInPaperOrderAndQuitChangesAreSaved() throws Exception {
        on(PlayerCreateEvent.class, e -> e.player().sendMessage(Text.text("early")));
        on(PlayerSpawnLocationEvent.class, e -> { });
        on(PlayerJoinEvent.class, e -> { });
        on(InventoryCloseEvent.class, e -> { });
        List<Boolean> onlineAtQuit = new CopyOnWriteArrayList<>();
        on(PlayerQuitEvent.class, e -> {
            onlineAtQuit.add(core.playerByUuid(e.player().uniqueId()) != null);
            assertTrue(e.player().teleportNow(DEST));
        });
        on(PlayerConnectionCloseEvent.class, e -> { });
        java.util.UUID id;
        try (TestClient c = TestClient.join(port, "Alex")) {   // join 은 첫 play 패킷부터 LoginPlay 를 기다린다
            id = c.uuid;
            Player p = online(c);
            core.plugins().player(p).openBlockMenu(BlockMenu.CRAFTING_TABLE, 0, 0, 0, true);
            until(p::hasOpenContainer, "창이 열린다");
        }
        until(() -> log.contains("PlayerConnectionCloseEvent") || log.size() >= 6, "퇴장이 끝난다");
        assertEquals(List.of("PlayerCreateEvent", "PlayerSpawnLocationEvent", "PlayerJoinEvent",
                "InventoryCloseEvent", "PlayerQuitEvent", "PlayerConnectionCloseEvent"), log);
        assertEquals(List.of(true), onlineAtQuit);
        assertNull(core.playerByUuid(id));
        assertTrue(PlayerData.awaitIo(10, TimeUnit.SECONDS));
        var saved = PlayerData.load(core.world().worldDir(), id);
        assertNotNull(saved);
        assertEquals(DEST.x(), saved.x());
        assertEquals(DEST.z(), saved.z());
    }

    /** 첫 패킷 앞 새치기 없음: PlayerCreateEvent 에서 보낸 글은 LoginPlay 뒤, 조인 이벤트에서 보낸 글은 스폰 텔레포트 뒤·탭 앞(Paper 순서). */
    @Test
    void messagesFromHandlersKeepTheJoinOrder() throws Exception {
        on(PlayerCreateEvent.class, e -> e.player().sendMessage(Text.text("early")));
        on(PlayerJoinEvent.class, e -> {
            e.joinMessage(null);
            e.player().sendMessage(Text.text("hello"));
        });
        try (TestClient c = TestClient.open(port)) {
            c.write(0x00, b -> { Types.writeVarInt(b, org.domi.furnace.api.GameVersion.PROTOCOL); Types.writeString(b, "localhost"); b.writeShort(25565); Types.writeVarInt(b, 2); });
            c.write(0x00, b -> { Types.writeString(b, "Alex"); Types.writeUuid(b, new java.util.UUID(0, 0)); });
            c.await(0x02);
            c.write(0x03, null);
            c.write(0x07, b -> Types.writeVarInt(b, 0));
            c.await(0x03);
            c.write(0x03, null);
            List<Integer> ids = drain(c, 1_500);
            assertEquals(org.domi.furnace.server.net.protocol.PacketIds.PLAY_CLIENTBOUND_LOGIN, ids.get(0), "첫 play 패킷은 LoginPlay: " + ids);
            assertEquals(2, ids.stream().filter(i -> i == SYSTEM_CHAT).count(), ids.toString());
            int spawn = ids.indexOf(SyncPlayerPosition.ID), tab = ids.indexOf(org.domi.furnace.server.net.protocol.play.PlayerInfoUpdate.ID);
            int last = ids.lastIndexOf(SYSTEM_CHAT);
            assertTrue(spawn < last && last < tab, "스폰 " + spawn + ", 글 " + last + ", 탭 " + tab);
        }
    }

    /** 접속·퇴장 처리기가 오래 막혀도 이미 들어온 모든 접속자의 네트워크 응답은 곧바로 온다. */
    @Test
    void blockedHandlersDoNotStallOtherConnections() throws Exception {
        int n = 2 * Runtime.getRuntime().availableProcessors();   // 이벤트 루프 수만큼 — 막힌 접속과 같은 루프를 쓰는 접속이 반드시 있다
        List<TestClient> others = new ArrayList<>();
        CountDownLatch gate = new CountDownLatch(1), entered = new CountDownLatch(1);
        try {
            for (int i = 0; i < n; i++) {
                TestClient c = TestClient.join(port, "Bot" + i);
                others.add(c);
                online(c);
            }
            for (TestClient c : others) drain(c, 60);
            Consumer<Object> block = e -> {
                entered.countDown();
                try {
                    gate.await(20, TimeUnit.SECONDS);
                } catch (InterruptedException ex) {
                    throw new IllegalStateException(ex);
                }
            };
            on(PlayerQuitEvent.class, block::accept);
            others.remove(0).close();
            assertTrue(entered.await(10, TimeUnit.SECONDS));
            long t0 = System.nanoTime();
            for (TestClient c : others) ping(c, 7);
            for (TestClient c : others) assertEquals(7, c.await(PONG).readLong());
            long ms = (System.nanoTime() - t0) / 1_000_000;
            assertTrue(ms < 2_000, "퇴장 처리기가 막힌 동안의 응답 " + ms + "ms");
            assertEquals(1, gate.getCount());
        } finally {
            gate.countDown();
            for (TestClient c : others) c.close();
        }
    }

    /** 메뉴 잠금을 쥔 채(창 클릭 처리기) 전역 스레드의 결과를 기다리는 region 이 있어도 퇴장이 그 잠금을 기다리다 함께 서지 않는다. */
    @Test
    void quitDoesNotDeadlockWithARegionWaitingOnTheGlobalThread() throws Exception {
        CountDownLatch quit = new CountDownLatch(1), holding = new CountDownLatch(1), leaving = new CountDownLatch(1);
        List<String> answer = new CopyOnWriteArrayList<>();
        on(PlayerQuitEvent.class, e -> quit.countDown());
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = online(c);
            core.world().runAt(p.x(), p.z(), r -> {
                try (var held = p.menuLock().hold()) {
                    holding.countDown();
                    leaving.await(10, TimeUnit.SECONDS);
                    // 퇴장이 먼저 전역 스레드에 들어가 이 region 을 기다리는 사이에 전역의 결과를 기다린다(월드 만들기 버튼 꼴)
                    Thread.sleep(200);
                    answer.add(sched.global().submit(() -> "ok").get(10, TimeUnit.SECONDS));
                } catch (Exception ex) {
                    answer.add(ex.toString());
                }
            });
            assertTrue(holding.await(10, TimeUnit.SECONDS));
            c.close();
            leaving.countDown();
            assertTrue(quit.await(15, TimeUnit.SECONDS), "퇴장 이벤트가 돈다: " + answer);
            assertEquals(List.of("ok"), answer);
            until(() -> core.playerByUuid(c.uuid) == null, "접속자 목록에서 빠진다");
        }
    }

    /** 전역 스레드의 작업이 창 열기 결과를 기다리는 사이 그 플레이어가 끊겨 퇴장이 전역 스레드 줄에 서 있어도 서로 기다리지 않는다. */
    @Test
    void openingAWindowOnTheGlobalThreadWhileTheQuitIsQueued() throws Exception {
        on(PlayerQuitEvent.class, e -> { });
        CountDownLatch busy = new CountDownLatch(1);
        try (TestClient c = TestClient.join(port, "Alex")) {
            Player p = online(c);
            var opened = sched.global().submit(() -> {
                busy.countDown();
                try {
                    until(() -> PlayerData.hasPendingSave(core.world().worldDir(), c.uuid), "퇴장이 줄에 선다");
                    return core.plugins().player(p).openBlockMenu(BlockMenu.CRAFTING_TABLE, 0, 0, 0, true).get(5, TimeUnit.SECONDS).toString();
                } catch (Exception ex) {
                    return ex.toString();
                }
            });
            assertTrue(busy.await(10, TimeUnit.SECONDS));
            c.close();
            assertEquals("true", opened.get(15, TimeUnit.SECONDS));
            until(() -> log.contains("PlayerQuitEvent") && core.playerByUuid(c.uuid) == null, "퇴장이 끝난다");
        }
    }

    /** 여럿이 한꺼번에 드나들며 처리기가 저마다 월드를 만져도 모두 끝나고 처리기가 던지지 않는다. */
    @Test
    void manyJoinsAndQuitsTouchingTheWorldAllFinish() throws Exception {
        int n = 24;
        List<String> failures = new CopyOnWriteArrayList<>();
        java.util.concurrent.atomic.AtomicInteger joins = new java.util.concurrent.atomic.AtomicInteger(), quits = new java.util.concurrent.atomic.AtomicInteger();
        java.util.function.BiConsumer<org.domi.furnace.api.entity.Player, Boolean> touch = (pl, mustLoad) -> {
            try (var access = sched.global().openRegionAccess()) {
                var at = pl.location();
                int x = (int) Math.floor(at.x()), z = (int) Math.floor(at.z());
                if (org.domi.furnace.server.world.RegionBorrow.claimChunk(core.world(), x >> 4, z >> 4)) {
                    core.world().regionizer().ownerOf(x >> 4, z >> 4).level().getBlockState(new org.domi.furnace.server.block.Pos(x, -50, z));
                } else if (mustLoad) {
                    failures.add("빌리지 못했다: " + pl.name());
                }
            } catch (Throwable t) {
                failures.add(t.toString());
            }
        };
        on(PlayerJoinEvent.class, e -> { touch.accept(e.player(), false); joins.incrementAndGet(); });
        on(PlayerQuitEvent.class, e -> { touch.accept(e.player(), true); quits.incrementAndGet(); });
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(8)) {
            List<java.util.concurrent.Future<?>> all = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                String name = "Bot" + i;
                all.add(pool.submit(() -> {
                    try (TestClient c = TestClient.join(port, name)) {
                        drain(c, 100);
                    }
                    return null;
                }));
            }
            for (var f : all) f.get(40, TimeUnit.SECONDS);
        }
        until(() -> quits.get() == n, "모두 나간다: 접속 " + joins.get() + ", 퇴장 " + quits.get());
        assertEquals(n, joins.get());
        assertEquals(List.of(), failures);
        assertTrue(PlayerData.awaitIo(10, TimeUnit.SECONDS));
    }

    /** 조인 이벤트가 도는 중에 끊기면: 조인이 끝난 뒤 퇴장이 한 번 돌고, 접속자 목록에 남지 않고, 저장된다. 그 사이 받은 패킷은 버려진다. */
    @Test
    void closingDuringTheJoinEventQuitsAfterwards() throws Exception {
        CountDownLatch gate = new CountDownLatch(1), entered = new CountDownLatch(1);
        on(PlayerJoinEvent.class, e -> {
            entered.countDown();
            try {
                gate.await(20, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                throw new IllegalStateException(ex);
            }
            log.add("join done");
        });
        on(PlayerQuitEvent.class, e -> { });
        java.util.UUID id;
        try (TestClient c = TestClient.join(port, "Alex")) {
            id = c.uuid;
            assertTrue(entered.await(10, TimeUnit.SECONDS));
            ping(c, 3);
        }
        Thread.sleep(300);
        gate.countDown();
        until(() -> log.contains("PlayerQuitEvent"), "퇴장 이벤트가 온다: " + log);
        until(() -> core.playerByUuid(id) == null, "접속자 목록에서 빠진다");
        assertEquals(List.of("PlayerJoinEvent", "join done", "PlayerQuitEvent"), log);
        assertTrue(PlayerData.awaitIo(10, TimeUnit.SECONDS));
        assertNotNull(PlayerData.load(core.world().worldDir(), id));
    }

    /** 조인 이벤트 중 받은 패킷은 접속을 마친 뒤 처리된다. */
    @Test
    void packetsReceivedDuringTheJoinEventAreHandledAfterwards() throws Exception {
        CountDownLatch gate = new CountDownLatch(1);
        on(PlayerJoinEvent.class, e -> {
            try {
                gate.await(20, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                throw new IllegalStateException(ex);
            }
        });
        try (TestClient c = TestClient.join(port, "Alex")) {
            ping(c, 11);
            Thread.sleep(200);
            gate.countDown();
            assertEquals(11, c.await(PONG).readLong());
        }
    }

    /** 조인 이벤트에서 내보내면: 접속 알림 없이 끝나고 퇴장 이벤트의 까닭은 KICKED. */
    @Test
    void kickInsideTheJoinEvent() throws Exception {
        on(PlayerJoinEvent.class, e -> e.player().kick(Text.text("no")));
        List<Object> reasons = new CopyOnWriteArrayList<>();
        on(PlayerQuitEvent.class, e -> reasons.add(e.reason()));
        try (TestClient c = TestClient.join(port, "Alex")) {
            c.await(org.domi.furnace.server.net.protocol.play.Disconnect.ID);
        }
        until(() -> !reasons.isEmpty(), "퇴장 이벤트가 온다");
        assertEquals(List.of(org.domi.furnace.api.net.QuitReason.KICKED), reasons);
    }

    /** 퇴장 이벤트가 전역에서 도는 중에 네트워크가 멈춰도(서버 종료) 퇴장 저장을 기다려 남긴다. */
    @Test
    void stoppingTheNetworkWhileTheQuitEventRunsKeepsTheSave() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        on(PlayerQuitEvent.class, e -> {
            entered.countDown();
            try {
                Thread.sleep(1_500);
            } catch (InterruptedException ex) {
                throw new IllegalStateException(ex);
            }
            assertTrue(e.player().teleportNow(DEST));
        });
        java.util.UUID id;
        try (TestClient c = TestClient.join(port, "Alex")) {
            id = c.uuid;
            online(c);
        }
        assertTrue(entered.await(10, TimeUnit.SECONDS));
        server.stop();
        server = null;
        assertTrue(PlayerData.awaitIo(20, TimeUnit.SECONDS));
        var saved = PlayerData.load(core.world().worldDir(), id);
        assertNotNull(saved);
        assertEquals(DEST.x(), saved.x());
        assertNull(core.playerByUuid(id));
    }

    /** 나가자마자 다시 들어와도 퇴장 이벤트에서 바꾼 것이 새 접속에 보인다(저장 → 읽기 순서). */
    @Test
    void rejoiningWhileTheQuitEventRunsSeesTheNewSave() throws Exception {
        on(PlayerQuitEvent.class, e -> {
            try {
                Thread.sleep(400);
            } catch (InterruptedException ex) {
                throw new IllegalStateException(ex);
            }
            assertTrue(e.player().teleportNow(DEST));
        });
        try (TestClient c = TestClient.join(port, "Alex")) { online(c); }
        try (TestClient c = TestClient.join(port, "Alex")) {
            assertEquals(DEST.x(), online(c).x());
        }
    }
}
