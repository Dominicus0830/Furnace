// 틱 속도·정지·step·sprint(Furnace API 의 TickControl 이 쓰는 ServerCore 쪽. 1.20.1 에는 /tick 명령이 없다)와 전역·region 틱 반영.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TickSprintTest {

    @TempDir Path tmp;
    FurnaceSchedulerImpl sched;
    ServerCore core;
    CommandSource src;

    @BeforeEach
    void setUp() {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        src = CommandSource.console(core);
    }

    @AfterEach
    void tearDown() { sched.close(); }

    private int run(String cmd) throws CommandSyntaxException { return core.commands().performPrefixedCommandAsync(src, cmd).join().result(); }

    @Test
    void rateChangesTickPeriodAndGlobalTickCount() {
        TickState ts = core.tickState();
        assertEquals(20.0f, ts.rate());
        assertEquals(50_000_000L, ts.nanosPerTick());
        long t0 = core.clock().gameTime();
        core.scheduledTick();
        assertEquals(t0 + 1, core.clock().gameTime(), "20 TPS 는 반복마다 한 틱");
        core.setTickRate(40);
        assertEquals(25_000_000L, ts.nanosPerTick());
        assertEquals(25_000_000L, core.world().tickNanos(), "region 틱 주기도 바뀐다");
        long t1 = core.clock().gameTime();
        core.scheduledTick();
        assertEquals(t1 + 2, core.clock().gameTime(), "40 TPS 는 반복마다 두 틱");
        core.setTickRate(10);
        long t2 = core.clock().gameTime();
        core.scheduledTick();
        core.scheduledTick();
        assertEquals(t2 + 1, core.clock().gameTime(), "10 TPS 는 두 번에 한 틱");
        core.setTickRate(20);
        assertEquals(50_000_000L, core.world().tickNanos());
    }

    @Test
    void freezeStopsGlobalTicksAndStepAdvancesExactly() {
        TickState ts = core.tickState();
        assertFalse(core.stepTicks(1), "정지 중이 아니면 step 은 없다");
        core.setTickFrozen(true);
        long t0 = core.clock().gameTime();
        core.scheduledTick();
        core.scheduledTick();
        assertEquals(t0, core.clock().gameTime(), "정지 중에는 시간이 가지 않는다");
        assertTrue(core.stepTicks(3));
        assertEquals(3, ts.globalStepsLeft());
        for (int i = 0; i < 5; i++) core.scheduledTick();
        assertEquals(t0 + 3, core.clock().gameTime(), "step 3 은 정확히 3 틱");
        assertEquals(0, ts.globalStepsLeft());
        core.setTickFrozen(false);
        long t1 = core.clock().gameTime();
        core.scheduledTick();
        assertEquals(t1 + 1, core.clock().gameTime());
    }

    @Test
    void tickTimeSamplesKeepLastHundred() {
        TickState ts = core.tickState();
        for (int i = 1; i <= 100; i++) ts.record(i * 1_000_000L);
        assertEquals(100, ts.sampleCopy().length);
        assertTrue(ts.averageTickNanos() > 0);
        // 표본은 100 개 고리 — 101 번째는 가장 오래된 것을 덮는다
        ts.record(500_000_000L);
        long[] after = ts.sampleCopy();
        assertEquals(500_000_000L, after[0]);
        assertEquals(2_000_000L, after[1]);
    }

    /**
     * 전역 틱 반복을 쉬지 않고 불러 sprint 를 끝까지(넉넉한 상한 60초). 매번 lockstep 을 확인한다:
     * 전역이 시작한 sprint 틱 ≤ 참여 region 들이 마친 틱의 최솟값 + 1.
     */
    private void sprintToEnd(TickState ts) throws InterruptedException {
        long deadline = System.nanoTime() + 60_000_000_000L;
        while (ts.sprinting()) {
            assertTrue(System.nanoTime() < deadline, "sprint 가 60초 안에 끝나지 않았다");
            core.scheduledTick();
            int gen = ts.sprintGeneration();
            long global = ts.sprintGlobalDone();
            long min = Long.MAX_VALUE;
            for (var w : core.worlds()) min = Math.min(min, w.regionizer().sprintMinDone(gen));
            if (ts.sprinting() && ts.sprintGeneration() == gen && min != Long.MAX_VALUE) {
                assertTrue(global <= min + 1, "전역 " + global + " 이 region 최솟값 " + min + " + 1 을 앞섰다");
            }
            Thread.onSpinWait();
        }
    }

    /** 그 칸의 청크를 가진 region 에서 갑옷 거치대를 만든다(강제 로드 청크라 엔티티 틱을 받는다 — tickCount 가 진행 틱 수). */
    private org.domi.furnace.server.entity.ArmorStand stand(org.domi.furnace.server.world.World w, double x, double z) throws Exception {
        return w.submitAtChunk(ChunkPos.ofBlock(x, z), r -> {
            var lvl = r.level();
            var e = new org.domi.furnace.server.entity.ArmorStand(lvl, lvl.nextEntityId());
            e.moveTo(x, -60, z, 0, 0);
            lvl.addFreshEntity(e);
            return e;
        }).get();
    }

    private int ticksOf(org.domi.furnace.server.world.World w, org.domi.furnace.server.entity.Entity e) throws Exception {
        return w.submitAtChunk(ChunkPos.ofBlock(e.x(), e.z()), r -> e.tickCount).get();
    }

    /** 그 칸의 region 이 n 번 더 돌 때까지 기다린다(넉넉한 상한 30초). */
    private void awaitRegionTicks(org.domi.furnace.server.world.World w, double x, double z, int n) throws Exception {
        var cp = ChunkPos.ofBlock(x, z);
        long start = w.submitAtChunk(cp, r -> r.tickCount()).get();
        long deadline = System.nanoTime() + 30_000_000_000L;
        while (w.submitAtChunk(cp, r -> r.tickCount()).get() < start + n) {
            assertTrue(System.nanoTime() < deadline, "region 이 돌지 않는다");
            Thread.onSpinWait();
        }
    }

    @Test
    void heldRegionDoesNotRunPlayerTicks_whileWaitingForSlowGlobal() throws Exception {
        var world = core.world();
        var p = new org.domi.furnace.server.entity.Player(world.entityIds().next(), java.util.UUID.randomUUID(), "A",
                new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        world.submitAtChunk(new ChunkPos(0, 0), r -> {
            r.adopt(p);
            return null;
        }).get();
        world.startTicking();
        TickState ts = core.tickState();
        awaitRegionTicks(world, 8, 8, 2);
        int before = world.submitAtChunk(new ChunkPos(0, 0), r -> p.attackStrengthTicker).get();
        long start = System.nanoTime();
        core.startSprint(100);
        // 전역을 느리게(반복 사이 10ms) — region 은 대부분 전역을 기다린다
        long deadline = System.nanoTime() + 60_000_000_000L;
        while (ts.sprinting()) {
            assertTrue(System.nanoTime() < deadline);
            core.scheduledTick();
            Thread.sleep(10);
        }
        long elapsedTicks = (System.nanoTime() - start) / 50_000_000L;
        int after = world.submitAtChunk(new ChunkPos(0, 0), r -> p.attackStrengthTicker).get();
        // sprint 100 틱 + sprint 앞뒤로 평소 주기(50ms)로 돈 틱만. 기다리는 차례(100µs 마다)가 플레이어를 틱하면 수천이 된다
        assertTrue(after - before >= 100, "sprint 틱만큼은 진행: " + (after - before));
        assertTrue(after - before <= 100 + elapsedTicks + 5, "기다리는 차례는 플레이어 틱이 아니다: " + (after - before) + ", 경과 " + elapsedTicks);
    }

    @Test
    void sprintGivesEveryRegionExactlyNWorldTicks_evenWhenRegionsWouldMergeMidSprint() throws Exception {
        var world = core.world();
        // 구역(16 청크) 0 과 3 — 병합 반경 1 로는 따로인 두 region. 강제 로드라 엔티티가 틱을 받는다
        assertEquals(1, run("forceload add 8 8"));
        assertEquals(1, run("forceload add 776 8"));
        var sa = stand(world, 8.5, 8.5);
        var sb = stand(world, 776.5, 8.5);
        world.startTicking();
        TickState ts = core.tickState();
        core.setTickFrozen(true);   // 정지 중에는 엔티티가 틱을 받지 않는다 — sprint 틱만 센다
        awaitRegionTicks(world, 8, 8, 3);   // 정지 전 마지막 틱이 끝나도록 region 이 정지 상태로 몇 번 돈 뒤에 잰다
        awaitRegionTicks(world, 776, 8, 3);
        int ta = ticksOf(world, sa), tb = ticksOf(world, sb);
        core.startSprint(300);
        // sprint 도중 사이 구역 청크를 올려 두 region 이 합쳐지려 하게 한다(새로 생긴 region 은 sprint 에 참여하지 않는다)
        for (int i = 0; i < 5; i++) core.scheduledTick();
        for (int cx = 16; cx <= 32; cx += 16) {
            var cp = new ChunkPos(cx, 0);
            world.submitAtChunk(cp, r -> r.loadChunk(cp));
        }
        sprintToEnd(ts);
        assertTrue(ts.frozen());
        awaitRegionTicks(world, 8, 8, 3);   // 끝난 뒤 병합이 일어나도 정지 중이라 그대로
        assertEquals(ta + 300, ticksOf(world, sa), "구역 A 는 정확히 300 틱 진행");
        assertEquals(tb + 300, ticksOf(world, sb), "구역 B 는 정확히 300 틱 진행");
    }

    @Test
    void sprintRunsGlobalAndRegionTicksWithoutWaiting_thenRestoresFreeze() throws Exception {
        var world = core.world();
        world.submitAtChunk(new ChunkPos(0, 0), r -> r.loadChunk(new ChunkPos(0, 0))).get();
        world.startTicking();
        TickState ts = core.tickState();
        core.setTickFrozen(true);
        long t0 = core.clock().gameTime();
        long r0 = world.submitAtChunk(new ChunkPos(0, 0), r -> r.tickCount()).get();
        long start = System.nanoTime();
        core.startSprint(200);
        assertTrue(ts.sprinting());
        assertFalse(ts.frozen(), "sprint 중에는 정지를 푼다");
        sprintToEnd(ts);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
        assertEquals(t0 + 200, core.clock().gameTime(), "전역 시계는 정확히 200 틱");
        long r1 = world.submitAtChunk(new ChunkPos(0, 0), r -> r.tickCount()).get();
        assertTrue(r1 - r0 >= 200, "region 도 200 틱 이상 돌았다: " + (r1 - r0));
        assertTrue(elapsedMs < 60_000, "넉넉한 상한(20 TPS 로 10초 걸릴 일): " + elapsedMs + "ms");
        assertTrue(ts.frozen(), "끝나면 원래 정지 상태로");
        assertFalse(core.finishSprint(), "멈출 sprint 가 없다");
        // 도중에 멈춤: 정지 상태 복구
        core.setTickFrozen(false);
        core.startSprint(24000);
        core.scheduledTick();
        assertTrue(core.finishSprint());
        assertFalse(ts.sprinting());
        assertFalse(ts.frozen());
        // sprint 중 freeze 는 sprint 를 먼저 멈춘다
        core.startSprint(24000);
        core.setTickFrozen(true);
        assertFalse(ts.sprinting());
        assertTrue(ts.frozen());
        // 이미 sprint 중에 다시 sprint: 다시 시작하고 그 시점(풀린) 상태를 기억한다
        core.startSprint(100);
        assertTrue(core.startSprint(50));
        assertEquals(50, ts.sprintTicks());
        assertFalse(ts.frozen());
        core.finishSprint();
        assertFalse(ts.frozen());
    }
}
