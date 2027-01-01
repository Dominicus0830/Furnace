// region 은 되도록 마지막에 돌린 워커가 계속 맡는다(코어를 옮기면 캐시를 다시 채운다). 워커가 바쁘면 아무나 맡고, 여러 region 은 여전히 함께 돈다.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RegionHomeWorkerTest {

    private final List<AutoCloseable> closers = new ArrayList<>();
    private final List<ExecutorService> pools = new ArrayList<>();

    @AfterEach
    void tearDown() throws Exception {
        for (int i = closers.size() - 1; i >= 0; i--) closers.get(i).close();
        for (ExecutorService e : pools) e.shutdownNow();
    }

    private World world(long tickNanos, SharedScheduler pool) {
        FurnaceSchedulerImpl sched = new FurnaceSchedulerImpl(tickNanos, 1);
        closers.add(sched::close);
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        ExecutorService io = Executors.newSingleThreadExecutor(), gen = Executors.newSingleThreadExecutor();
        pools.add(io);
        pools.add(gen);
        World w = new World(DimensionType.OVERWORLD, new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(1), sched, pool, 4, 1, 2, 2,
                reg.directBits(), 7, io, gen);
        w.configurePersistence(Integer.MAX_VALUE, Integer.MAX_VALUE);
        return w;
    }

    private SharedScheduler pool(int threads) {
        SharedScheduler p = new SharedScheduler(threads, "furnace-region-test-", 0L);   // 대기가 정확한 플랫폼의 길
        p.start();
        closers.add(p::close);
        return p;
    }

    /** regions 개의 region 을 ticks 번씩 돌리며(한 번에 work 만큼 잔다) region 마다 돌린 스레드를 차례대로 적는다. */
    private List<List<Thread>> run(World w, int regions, int ticks, long work) throws Exception {
        List<List<Thread>> seen = new ArrayList<>();
        CountDownLatch done = new CountDownLatch(regions);
        for (int i = 0; i < regions; i++) {
            List<Thread> mine = new ArrayList<>();
            seen.add(mine);
            ChunkPos cp = new ChunkPos(i * 4096, 0);
            long key = Regionizer.chunkKey(cp.x(), cp.z());
            w.runAtChunk(cp, r -> {
                r.chunkAtBlocking(cp);
                r.schedule(key, new java.util.function.Consumer<Region>() {
                    @Override public void accept(Region at) {
                        mine.add(Thread.currentThread());
                        if (work > 0) LockSupport.parkNanos(work);
                        if (mine.size() >= ticks) done.countDown();
                        else at.schedule(key, this, 1);
                    }
                }, 1);
            });
        }
        assertTrue(done.await(60, TimeUnit.SECONDS), "틱이 끝나지 않았다");
        return seen;
    }

    private static int moves(List<Thread> threads) {
        int n = 0;
        for (int i = 1; i < threads.size(); i++) if (threads.get(i) != threads.get(i - 1)) n++;
        return n;
    }

    /** 틱이 주기보다 길어 쉬지 않고 도는 region(500명이 모인 곳). */
    @Test
    void overloadedRegionStaysOnItsWorker() throws Exception {
        int moved = moves(run(world(2_000_000L, pool(8)), 1, 300, 4_000_000L).getFirst());
        assertTrue(moved <= 60, "300틱 동안 다른 워커로 옮긴 횟수 " + moved);
    }

    /** 틱 사이에 쉬는 region: 다음 마감에 맞춰 깨는 것은 그 region 을 돌리던 워커다. */
    @Test
    void idleBetweenTicksStillStays() throws Exception {
        int moved = moves(run(world(10_000_000L, pool(8)), 1, 200, 0L).getFirst());
        assertTrue(moved <= 60, "200틱 동안 다른 워커로 옮긴 횟수 " + moved);
    }

    /** 같은 때 마감인 region 여섯: 저마다 자기 워커에 붙고, 겹쳐 돈다(한 워커에 줄 서면 틱 간격이 여섯 배가 된다). */
    @Test
    void regionsKeepTheirWorkersAndRunTogether() throws Exception {
        World w = world(20_000_000L, pool(8));
        long t0 = System.nanoTime();
        List<List<Thread>> seen = run(w, 6, 150, 8_000_000L);
        long ms = (System.nanoTime() - t0) / 1_000_000L;
        int moved = 0;
        for (List<Thread> s : seen) moved += moves(s);
        assertTrue(moved <= 6 * 150 / 3, "여섯 region 이 900틱 동안 옮긴 횟수 " + moved);
        assertTrue(ms < 150 * 40, "여섯이 함께 돌면 약 3초, 줄 서면 7초가 넘는다: " + ms + "ms");
    }

    /** region 이 워커보다 많고 모두 밀려도 붙잡기 때문에 굶는 region 이 없다. */
    @Test
    void moreRegionsThanWorkersShareFairly() throws Exception {
        World w = world(5_000_000L, pool(2));
        int regions = 6;
        long[] ticks = new long[regions];
        for (int i = 0; i < regions; i++) {
            int n = i;
            ChunkPos cp = new ChunkPos(i * 4096, 0);
            long key = Regionizer.chunkKey(cp.x(), cp.z());
            w.submitAtChunk(cp, r -> {
                r.chunkAtBlocking(cp);
                r.schedule(key, new java.util.function.Consumer<Region>() {
                    @Override public void accept(Region at) {
                        ticks[n]++;
                        LockSupport.parkNanos(4_000_000L);
                        at.schedule(key, this, 1);
                    }
                }, 1);
                return null;
            }).get(10, TimeUnit.SECONDS);
        }
        Thread.sleep(300);
        long[] from = ticks.clone();
        Thread.sleep(2000);
        long min = Long.MAX_VALUE, max = 0;
        for (int i = 0; i < regions; i++) {
            long d = ticks[i] - from[i];
            min = Math.min(min, d);
            max = Math.max(max, d);
        }
        assertTrue(min > 50 && max <= min * 3 / 2, "region 마다 돈 틱 수 최소 " + min + " 최대 " + max);
    }
}
