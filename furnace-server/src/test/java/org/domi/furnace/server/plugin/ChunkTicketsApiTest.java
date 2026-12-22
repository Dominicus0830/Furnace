// 플러그인 청크 티켓 API(W4/46번): 걸면 올라와 있고, 겹치면 세고, 놓거나 플러그인이 꺼지면 풀리고, 엔티티 틱 단계를 주며, 한도를 지킨다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.world.ChunkTickets;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChunkTicketsApiTest {

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private FurnacePlugin alpha, beta;

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"), org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        core.world().configurePersistence(1_000_000, 2);   // 퇴출 유예 2틱 — 티켓이 없으면 금방 내려간다
        Path dir = tmp.resolve("plugins");
        PluginSystemTest.jar(dir.resolve("a.jar"), "furnace-plugin.yml", "name: Alpha\nversion: 1\nmain: org.domi.furnace.server.plugin.TestPlugins$Alpha\n", TestPlugins.Alpha.class);
        PluginSystemTest.jar(dir.resolve("b.jar"), "furnace-plugin.yml", "name: Beta\nversion: 1\nmain: org.domi.furnace.server.plugin.TestPlugins$Beta\n", TestPlugins.Beta.class);
        host = new PluginHost(core, dir);
        host.pluginsImpl().loadAll();
        host.pluginsImpl().enableAll();
        alpha = host.plugins().plugin("Alpha");
        beta = host.plugins().plugin("Beta");
    }

    @AfterEach
    void tearDown() throws Exception {
        host.pluginsImpl().disableAll();
        host.pluginsImpl().closeAll();
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private org.domi.furnace.api.world.World api() { return host.world("minecraft:overworld"); }

    private void ticks(int n) throws Exception {
        for (int i = 0; i < n; i++) core.world().tickOnce().get(30, TimeUnit.SECONDS);
    }

    @Test
    void ticketLoadsAndHoldsChunksUntilReleased() throws Exception {
        var tickets = host.chunkTickets();
        var w = api();
        // 티켓 없이 올린 대조 청크는 유예(2틱)가 지나면 내려간다
        core.world().submitAtChunk(new ChunkPos(80, 80), r -> r.chunkAtBlocking(new ChunkPos(80, 80))).get(30, TimeUnit.SECONDS);
        var t = tickets.add(alpha, w, 40, 40, 1, false);
        t.loaded().get(30, TimeUnit.SECONDS);
        assertTrue(t.isActive());
        assertEquals(9, t.chunkCount());
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) assertTrue(w.isChunkLoaded(40 + dx, 40 + dz), dx + "," + dz);
        assertTrue(tickets.isHeld(w, 41, 39));
        assertFalse(tickets.isHeld(w, 42, 40));
        assertEquals(java.util.List.of(t), tickets.tickets(alpha));
        assertEquals(java.util.List.of(t), tickets.tickets(w));
        assertTrue(tickets.tickets(beta).isEmpty());
        ticks(12);
        assertFalse(w.isChunkLoaded(80, 80), "티켓이 없는 대조 청크는 내려갔다");
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) assertTrue(w.isChunkLoaded(40 + dx, 40 + dz), "티켓이 붙잡는다");

        t.release();
        assertFalse(t.isActive());
        assertFalse(tickets.isHeld(w, 40, 40));
        assertTrue(tickets.tickets(alpha).isEmpty());
        ticks(12);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) assertFalse(w.isChunkLoaded(40 + dx, 40 + dz), "놓으면 보통 규칙대로 내려간다");
        t.release();   // 두 번 놓아도 괜찮다
    }

    @Test
    void overlappingTicketsAreCounted() throws Exception {
        var tickets = host.chunkTickets();
        var w = api();
        var a = tickets.add(alpha, w, 40, 40, 2, false);
        var b = tickets.add(beta, w, 41, 40, 0, true);
        a.loaded().get(30, TimeUnit.SECONDS);
        b.loaded().get(30, TimeUnit.SECONDS);
        assertEquals(2, tickets.ticketsAt(w, 41, 40).size());
        assertEquals(1, tickets.ticketsAt(w, 38, 40).size());
        a.release();
        ticks(12);
        assertTrue(w.isChunkLoaded(41, 40), "다른 주인의 티켓이 붙잡고 있다");
        // 틱 티켓은 바닐라 /forceload 처럼 수준 31 이라 둘레 2칸(수준 33)까지 FULL 로 붙잡는다 — 그 밖만 내려간다
        assertTrue(w.isChunkLoaded(39, 40), "틱 티켓의 둘레 2칸");
        assertFalse(w.isChunkLoaded(38, 40));
        b.close();   // AutoCloseable
        ticks(12);
        assertFalse(w.isChunkLoaded(41, 40));
    }

    @Test
    void tickingTicketGivesEntityTickStage() throws Exception {
        var tickets = host.chunkTickets();
        var w = api();
        var holdOnly = tickets.add(alpha, w, 40, 40, 0, false);
        var ticking = tickets.add(beta, w, 44, 40, 0, true);
        holdOnly.loaded().get(30, TimeUnit.SECONDS);
        ticking.loaded().get(30, TimeUnit.SECONDS);
        ticks(2);
        // 엔티티 틱 단계(/execute if loaded 의 바닐라 조건과 같은 판정) — 붙잡기만 하는 티켓은 거짓, ticking 은 참
        assertFalse(isEntityTicking(40, 40));
        assertTrue(isEntityTicking(44, 40));
    }

    private boolean isEntityTicking(int cx, int cz) throws Exception {
        ChunkPos cp = new ChunkPos(cx, cz);
        return core.world().submitAtChunk(cp, r -> r.isEntityTickingLoaded(cx, cz)).get(30, TimeUnit.SECONDS);
    }

    @Test
    void disablingPluginReleasesItsTickets() throws Exception {
        var tickets = host.chunkTickets();
        var w = api();
        var a1 = tickets.add(alpha, w, 40, 40, 1, true);
        var a2 = tickets.add(alpha, w, 60, 60, 0, false);
        var b = tickets.add(beta, w, 70, 70, 0, false);
        a1.loaded().get(30, TimeUnit.SECONDS);
        a2.loaded().get(30, TimeUnit.SECONDS);
        b.loaded().get(30, TimeUnit.SECONDS);
        host.pluginsImpl().disable(alpha);
        assertFalse(a1.isActive());
        assertFalse(a2.isActive());
        assertTrue(b.isActive());
        assertTrue(tickets.tickets(alpha).isEmpty());
        assertEquals(java.util.List.of(b), tickets.tickets(w));
        assertThrows(IllegalStateException.class, () -> tickets.add(alpha, w, 40, 40), "꺼진 플러그인은 걸 수 없다");
        ticks(12);
        assertFalse(w.isChunkLoaded(40, 40));
        assertTrue(w.isChunkLoaded(70, 70));
    }

    @Test
    void releaseAllByWorld() throws Exception {
        var tickets = host.chunkTickets();
        var w = api();
        var a = tickets.add(alpha, w, 40, 40);
        var b = tickets.add(alpha, w, 50, 50);
        assertEquals(2, tickets.releaseAll(alpha, w));
        assertFalse(a.isActive());
        assertFalse(b.isActive());
        assertEquals(0, tickets.releaseAll(alpha));
    }

    @Test
    void tickingStageEndsWithTheTicketAndOverlapsAreCounted() throws Exception {
        var tickets = host.chunkTickets();
        var w = api();
        var a = tickets.add(alpha, w, 44, 40, 0, true);
        var b = tickets.add(alpha, w, 44, 40, 0, true);   // 같은 플러그인의 겹침
        a.loaded().get(30, TimeUnit.SECONDS);
        b.loaded().get(30, TimeUnit.SECONDS);
        ticks(2);
        assertTrue(isEntityTicking(44, 40));
        a.release();
        ticks(2);
        assertTrue(isEntityTicking(44, 40), "하나 남았다");
        b.release();
        ticks(2);
        assertFalse(isEntityTicking(44, 40), "모두 놓으면 엔티티 틱 단계도 끝난다");
    }

    @Test
    void quotaIsEnforcedAndFreedOnRelease() throws Exception {
        var impl = host.chunkTicketsImpl();
        impl.maxChunksPerOwner(10);
        var tickets = host.chunkTickets();
        var w = api();
        var a = tickets.add(alpha, w, 40, 40, 1, false);   // 9
        var b = tickets.add(alpha, w, 60, 60, 0, false);   // 10
        assertThrows(IllegalStateException.class, () -> tickets.add(alpha, w, 70, 70, 0, false), "11 번째 청크는 한도 밖");
        tickets.add(beta, w, 70, 70, 0, false).release();   // 다른 주인은 따로 센다
        b.release();
        var c = tickets.add(alpha, w, 70, 70, 0, false);    // 놓은 만큼 다시 걸 수 있다
        assertTrue(c.isActive());
        a.release();
        c.release();
    }

    @Test
    void limitDefaultsToConstantAndComesFromSettings() {
        var log = org.slf4j.LoggerFactory.getLogger("Furnace");
        java.util.Properties pr = new java.util.Properties();
        assertEquals(ChunkTickets.MAX_CHUNKS_PER_OWNER, PluginSettings.from(pr, log).chunkTicketLimit(), "기본값은 지금 상수 16384");
        assertEquals(PluginSettings.DEFAULT, PluginSettings.from(pr, log));
        assertEquals(ChunkTickets.MAX_CHUNKS_PER_OWNER, host.chunkTicketsImpl().maxChunksPerOwner());
        pr.setProperty("plugins.chunk-tickets.max-per-plugin", " 25 ");
        assertEquals(25, PluginSettings.from(pr, log).chunkTicketLimit());
        for (String bad : new String[] {"0", "-3", "abc", "", "999999999999"}) {
            pr.setProperty("plugins.chunk-tickets.max-per-plugin", bad);
            var e = assertThrows(IllegalArgumentException.class, () -> PluginSettings.from(pr, log), bad);
            assertTrue(e.getMessage().contains("plugins.chunk-tickets.max-per-plugin"), "어느 키가 문제인지 알린다: " + e.getMessage());
        }
    }

    @Test
    void configuredLimitIsEnforcedPerPlugin() throws Exception {
        host.pluginsImpl().settings(PluginSettings.DEFAULT.withChunkTicketLimit(9));
        assertEquals(9, host.chunkTicketsImpl().maxChunksPerOwner());
        var tickets = host.chunkTickets();
        var w = api();
        var a = tickets.add(alpha, w, 40, 40, 1, false);   // 9 = 한도
        var e = assertThrows(IllegalStateException.class, () -> tickets.add(alpha, w, 70, 70, 0, false));
        assertTrue(e.getMessage().contains("plugins.chunk-tickets.max-per-plugin") && e.getMessage().contains("9"), e.getMessage());
        tickets.add(beta, w, 60, 60, 1, false).release();   // 다른 플러그인은 따로 센다
        assertThrows(IllegalStateException.class, () -> tickets.add(beta, w, 60, 60, 2, false), "25 청크 한 번에도 한도 밖");
        a.release();
        // 한도를 올리면 바로 적용된다
        host.pluginsImpl().settings(PluginSettings.DEFAULT.withChunkTicketLimit(25));
        var big = tickets.add(alpha, w, 40, 40, 2, false);   // 25
        assertTrue(big.isActive());
        big.release();
    }

    @Test
    void validation() {
        var tickets = host.chunkTickets();
        var w = api();
        assertThrows(IllegalArgumentException.class, () -> tickets.add(alpha, w, 0, 0, -1, true));
        assertThrows(IllegalArgumentException.class, () -> tickets.add(alpha, w, 0, 0, ChunkTickets.MAX_RADIUS + 1, true));
        assertThrows(NullPointerException.class, () -> tickets.add(null, w, 0, 0));
    }

    /** 다른 스레드가 거는 도중 놓거나 플러그인이 꺼져도 개수가 어긋나 청크를 영영 붙잡거나 남의 몫을 깎지 않는다. */
    @Test
    void concurrentAddAndReleaseKeepCountsBalanced() throws Exception {
        var tickets = host.chunkTickets();
        var w = api();
        var keeper = tickets.add(beta, w, 40, 40, 0, false);   // 남의 몫 — 끝까지 남아야 한다
        keeper.loaded().get(30, TimeUnit.SECONDS);
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var adder = pool.submit(() -> {
                for (int i = 0; i < 150; i++) {
                    try {
                        tickets.add(alpha, w, 40, 40, 0, i % 2 == 0).release();
                    } catch (IllegalStateException e) {
                        // 한도·꺼짐 — 여기선 없다
                    }
                }
            });
            var releaser = pool.submit(() -> {
                for (int i = 0; i < 400; i++) for (var t : tickets.tickets(alpha)) t.release();   // 남이 건 티켓을 일찍 놓기
            });
            adder.get(60, TimeUnit.SECONDS);
            releaser.get(60, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        tickets.releaseAll(alpha);
        assertTrue(tickets.isHeld(w, 40, 40), "beta 의 티켓은 그대로");
        assertTrue(core.world().pluginHeld(40, 40));
        keeper.release();
        assertFalse(core.world().pluginHeld(40, 40), "모두 놓으면 개수가 0 — 새는 몫이 없다");
        assertFalse(isEntityTicking(40, 40));
    }
}
