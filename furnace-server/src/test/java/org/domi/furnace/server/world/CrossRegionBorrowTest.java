// region 스레드의 빌림(설계 docs/roadmap/cross-region-borrow-2026-12-05.md): region 틱 안에서 남의 region 을 만지면 그 틱이 끝나기를 기다려 빌리고,
// 자기 틱 끝에 돌려준다. 둘이 동시에 서로를 만지면 기다리며 서 있는 쪽이 자기 region 을 잠깐 빌려 줘 교착 없이 둘 다 성공한다.
// 빌려 줄 수 없는 서로 기다림(둘 다 잠금을 쥔 채)은 한도까지 기다리지 않고 곧바로 포기한다. 어느 순간에도 한 region 을 두 스레드가 함께 쥐지 않는다.
package org.domi.furnace.server.world;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CrossRegionBorrowTest {

    private FurnaceSchedulerImpl sched;
    private World w;

    @BeforeEach
    void setUp() {
        sched = new FurnaceSchedulerImpl(10_000_000L, 4);
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        w = new World(new SuperflatWorldSource(reg, 0), new ChunkWorkerPool(2), sched, 3, 4, 1, 2, 2,
                reg.directBits(), 7, java.util.concurrent.Executors.newSingleThreadExecutor(),
                java.util.concurrent.Executors.newSingleThreadExecutor());
        w.configurePersistence(Integer.MAX_VALUE, 2);
    }

    @AfterEach
    void tearDown() { sched.close(); }

    /** 구역(16 청크) x 번호의 청크 하나를 로드한다 — 멀리 떨어진 구역마다 region 하나. */
    private void load(int sectionX) throws Exception {
        ChunkPos cp = new ChunkPos(sectionX * 16, 0);
        w.submitAtChunk(cp, r -> r.chunkAtBlocking(cp)).get(5, TimeUnit.SECONDS);
    }

    private boolean owns(int sectionX) { return w.regionizer().ownerOf(sectionX * 16, 0).isOwnerThread(); }

    @Test
    void regionThreadBorrowsAnotherRegion_untilItsTickEnds() throws Exception {
        load(0);
        load(10);
        assertEquals(2, w.regionCount());
        long[] before = RegionBorrow.stats();
        boolean[] seen = w.submitAtChunk(new ChunkPos(0, 0), r -> new boolean[] {
                owns(10),                               // 처음엔 남의 region
                RegionBorrow.claimChunk(w, 160, 0),     // 빌린다
                owns(10) && owns(0)                     // 이제 둘 다 이 스레드 것
        }).get(5, TimeUnit.SECONDS);
        assertFalse(seen[0]);
        assertTrue(seen[1], "region 스레드도 남의 region 을 빌린다(예전: 거절)");
        assertTrue(seen[2]);
        assertTrue(RegionBorrow.stats()[0] > before[0]);
        // 틱이 끝나면 돌려준다 — 빌린 region 이 다시 제 스레드에서 돈다
        assertTrue(w.submitAtChunk(new ChunkPos(160, 0), r -> r.isOwnerThread()).get(5, TimeUnit.SECONDS));
        assertFalse(w.submitAtChunk(new ChunkPos(160, 0), r -> owns(0)).get(5, TimeUnit.SECONDS), "빌린 쪽 틱이 끝났으니 더는 쥐지 않는다");
    }

    @Test
    void twoRegionsTouchEachOtherAtTheSameMoment_bothSucceed() throws Exception {
        load(0);
        load(10);
        for (int round = 0; round < 20; round++) {
            CyclicBarrier both = new CyclicBarrier(2);
            long[] before = RegionBorrow.stats();
            CompletableFuture<Boolean> a = w.submitAtChunk(new ChunkPos(0, 0), r -> meet(both) && RegionBorrow.claimChunk(w, 160, 0) && owns(10) && owns(0));
            CompletableFuture<Boolean> b = w.submitAtChunk(new ChunkPos(160, 0), r -> meet(both) && RegionBorrow.claimChunk(w, 0, 0) && owns(0) && owns(10));
            assertTrue(a.get(5, TimeUnit.SECONDS), "round " + round + ": A 가 B 를 만졌다");
            assertTrue(b.get(5, TimeUnit.SECONDS), "round " + round + ": B 가 A 를 만졌다");
            assertEquals(before[2], RegionBorrow.stats()[2], "포기한 빌림 없음");
        }
        assertTrue(RegionBorrow.stats()[3] > 0, "서로 기다림은 빌려 주기로 풀렸다");
        assertTrue(w.submitAtChunk(new ChunkPos(0, 0), r -> r.isOwnerThread()).get(5, TimeUnit.SECONDS));
        assertTrue(w.submitAtChunk(new ChunkPos(160, 0), r -> r.isOwnerThread()).get(5, TimeUnit.SECONDS));
    }

    @Test
    void oneSideHoldsALockWhileWaiting_theOtherLendsAndBothSucceed() throws Exception {
        load(0);
        load(10);
        Object monitor = new Object();
        CyclicBarrier both = new CyclicBarrier(2);
        CompletableFuture<Boolean> a = w.submitAtChunk(new ChunkPos(0, 0), r -> {
            synchronized (monitor) {   // 잠금을 쥔 채 기다리는 쪽은 빌려 주지 못한다
                return meet(both) && RegionBorrow.claimChunk(w, 160, 0) && owns(10);
            }
        });
        CompletableFuture<Boolean> b = w.submitAtChunk(new ChunkPos(160, 0), r -> meet(both) && RegionBorrow.claimChunk(w, 0, 0) && owns(0));
        assertTrue(a.get(5, TimeUnit.SECONDS));
        assertTrue(b.get(5, TimeUnit.SECONDS));
    }

    @Test
    void bothHoldLocksWhileWaiting_giveUpQuickly_withoutDeadlock() throws Exception {
        load(0);
        load(10);
        Object ma = new Object(), mb = new Object();
        CyclicBarrier both = new CyclicBarrier(2);
        long t0 = System.nanoTime();
        CompletableFuture<Boolean> a = w.submitAtChunk(new ChunkPos(0, 0), r -> {
            synchronized (ma) {
                return meet(both) && RegionBorrow.claimChunk(w, 160, 0);
            }
        });
        CompletableFuture<Boolean> b = w.submitAtChunk(new ChunkPos(160, 0), r -> {
            synchronized (mb) {
                return meet(both) && RegionBorrow.claimChunk(w, 0, 0);
            }
        });
        boolean ra = a.get(5, TimeUnit.SECONDS), rb = b.get(5, TimeUnit.SECONDS);
        long ms = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - t0);
        assertFalse(ra && rb, "둘 다 잠금을 쥐면 적어도 한쪽은 포기한다");
        assertTrue(ms < RegionBorrow.WAIT_NANOS / 1_000_000L, "한도까지 기다리지 않고 고리를 찾아 포기한다: " + ms + "ms");
        assertTrue(w.submitAtChunk(new ChunkPos(0, 0), r -> r.isOwnerThread()).get(5, TimeUnit.SECONDS));
        assertTrue(w.submitAtChunk(new ChunkPos(160, 0), r -> r.isOwnerThread()).get(5, TimeUnit.SECONDS));
    }

    /**
     * 부하: region 넷이 틱마다 무작위로 다른 region 을 빌려 "쓰고", 전역 스레드도 섞인다. 쓰는 순간 그 region 을 다른 스레드가 함께 쓰고 있으면(빌려 준 주인이
     * 돌아왔거나 둘이 함께 쥠) 위반으로 센다. 교착 없이 끝나고, 위반·포기가 없어야 한다.
     */
    @Test
    void randomCrossAccessUnderLoad_noDeadlock_noDoubleOwner() throws Exception {
        int[] sections = {0, 10, 20, 30};
        for (int s : sections) load(s);
        assertEquals(sections.length, w.regionCount());
        List<AtomicReference<Thread>> using = new ArrayList<>();
        for (int i = 0; i < sections.length; i++) using.add(new AtomicReference<>());
        AtomicInteger violations = new AtomicInteger(), done = new AtomicInteger(), refused = new AtomicInteger();
        long failedBefore = RegionBorrow.stats()[2];
        List<CompletableFuture<?>> all = new ArrayList<>();
        int perRegion = 150;
        for (int n = 0; n < perRegion; n++) {
            for (int i = 0; i < sections.length; i++) {
                int self = i;
                all.add(w.submitAtChunk(new ChunkPos(sections[i] * 16, 0), r -> {
                    use(self, sections, using, violations);
                    for (int k = 0; k < 2; k++) {
                        int other = ThreadLocalRandom.current().nextInt(sections.length);
                        if (!RegionBorrow.claimChunk(w, sections[other] * 16, 0)) {
                            refused.incrementAndGet();
                            continue;
                        }
                        use(other, sections, using, violations);
                    }
                    done.incrementAndGet();
                    return null;
                }));
            }
            if (n % 10 == 0) {
                all.add(sched.global().submit(() -> {
                    try (var access = sched.global().openRegionAccess()) {
                        int other = ThreadLocalRandom.current().nextInt(sections.length);
                        if (RegionBorrow.claimChunk(w, sections[other] * 16, 0)) use(other, sections, using, violations);
                        else refused.incrementAndGet();
                    }
                    return null;
                }));
            }
        }
        CompletableFuture.allOf(all.toArray(CompletableFuture[]::new)).get(60, TimeUnit.SECONDS);
        assertEquals(perRegion * sections.length, done.get());
        assertEquals(0, violations.get(), "한 region 을 두 스레드가 함께 쓰지 않았다");
        assertEquals(0, refused.get(), "모든 빌림이 성공했다(잠금 없는 기다림은 늘 빌려 주기로 풀린다)");
        assertEquals(failedBefore, RegionBorrow.stats()[2]);
        assertTrue(RegionBorrow.stats()[0] > 0);
        for (int s : sections) assertTrue(w.submitAtChunk(new ChunkPos(s * 16, 0), r -> r.isOwnerThread()).get(5, TimeUnit.SECONDS), "구역 " + s + " 이 다시 돈다");
    }

    /** region i 를 잠깐 "쓴다": 이 스레드가 주인이어야 하고, 그 사이 다른 스레드가 같은 region 을 쓰면 위반. */
    private void use(int i, int[] sections, List<AtomicReference<Thread>> using, AtomicInteger violations) {
        if (!owns(sections[i])) {
            violations.incrementAndGet();
            return;
        }
        Thread me = Thread.currentThread();
        AtomicReference<Thread> slot = using.get(i);
        Thread prev = slot.get();
        if (prev != null && prev != me) violations.incrementAndGet();
        slot.set(me);
        Thread.onSpinWait();
        for (int k = 0; k < 200; k++) {
            if (slot.get() != me) {
                violations.incrementAndGet();
                break;
            }
        }
        slot.compareAndSet(me, null);
    }

    private static boolean meet(CyclicBarrier b) {
        try {
            b.await(5, TimeUnit.SECONDS);
            return true;
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }
}
