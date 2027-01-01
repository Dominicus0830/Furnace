// I-4: 같은 region 파일의 IO 작업은 FIFO, 다른 파일은 서로 막지 않는다. 바탕 풀이 닫혀도 순서대로 처리.
package org.domi.furnace.server.world.anvil;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class IoLanesTest {

    @Test
    void sameRegionFile_sameLane_differentFile_canDiffer() {
        IoLanes lanes = new IoLanes(Runnable::run, 16);
        assertSame(lanes.lane(0, 0), lanes.lane(31, 31));
        assertSame(lanes.lane(-1, -1), lanes.lane(-32, -32));
        boolean differs = false;
        for (int i = 1; i < 64 && !differs; i++) differs = lanes.lane(0, 0) != lanes.lane(i * 32, 0);
        assertTrue(differs, "샤딩이 한 레인으로 몰리면 안 된다");
    }

    @Test
    void saveThenLoad_sameFile_isFifo_evenWhenSaveIsSlow() throws Exception {
        var pool = Executors.newFixedThreadPool(8);
        IoLanes lanes = new IoLanes(pool, 4);
        CountDownLatch gate = new CountDownLatch(1);
        List<String> order = Collections.synchronizedList(new ArrayList<>());
        lanes.lane(3, 3).execute(() -> {
            try { gate.await(); } catch (InterruptedException e) { throw new RuntimeException(e); }
            order.add("save");
        });
        CountDownLatch loaded = new CountDownLatch(1);
        lanes.lane(5, 7).execute(() -> { order.add("load"); loaded.countDown(); });   // 같은 r.0.0.mca
        // 다른 파일 작업은 막힌 레인과 무관하게 돈다(같은 레인으로 샤딩되지 않는 파일을 고른다)
        int other = 1;
        while (lanes.lane(other * 32, 0) == lanes.lane(0, 0)) other++;
        CountDownLatch otherDone = new CountDownLatch(1);
        lanes.lane(other * 32, 0).execute(otherDone::countDown);
        assertTrue(otherDone.await(5, TimeUnit.SECONDS), "다른 파일 레인이 막혔다");
        assertFalse(loaded.await(100, TimeUnit.MILLISECONDS), "load 가 앞선 save 를 앞질렀다");
        gate.countDown();
        assertTrue(loaded.await(5, TimeUnit.SECONDS));
        assertEquals(List.of("save", "load"), order);
        pool.shutdown();
    }

    @Test
    void manyTasks_perLaneOrderPreserved() throws Exception {
        var pool = Executors.newFixedThreadPool(8);
        IoLanes lanes = new IoLanes(pool, 3);
        int files = 6, per = 2000;
        List<List<Integer>> seen = new ArrayList<>();
        for (int f = 0; f < files; f++) seen.add(Collections.synchronizedList(new ArrayList<>()));
        for (int i = 0; i < per; i++) {
            for (int f = 0; f < files; f++) {
                int ff = f, ii = i;
                lanes.lane(f * 32, 0).execute(() -> seen.get(ff).add(ii));
            }
        }
        pool.shutdown();
        assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS), "풀 종료가 레인을 비워야 한다");
        for (int f = 0; f < files; f++) {
            List<Integer> s = seen.get(f);
            assertEquals(per, s.size());
            for (int i = 0; i < per; i++) assertEquals(i, s.get(i));
        }
    }

    @Test
    void rejectedBackingPool_runsInlineInOrder() {
        var pool = Executors.newSingleThreadExecutor();
        pool.shutdown();
        IoLanes lanes = new IoLanes(pool, 2);
        List<Integer> seen = new ArrayList<>();
        lanes.lane(0, 0).execute(() -> seen.add(1));
        lanes.lane(0, 0).execute(() -> seen.add(2));
        assertEquals(List.of(1, 2), seen);
    }

    @Test
    void queuedWrites_countsWaitingSavesButNotReads() {
        List<Runnable> held = new ArrayList<>();
        IoLanes lanes = new IoLanes(held::add, 4);
        for (int i = 0; i < 5; i++) lanes.writeLane(i * 32, 0).execute(() -> { });
        lanes.readLane(7, 7).execute(() -> { });
        assertEquals(5, lanes.queuedWrites());
        assertEquals(6, lanes.totalBacklog());
        while (!held.isEmpty()) held.removeLast().run();
        assertEquals(0, lanes.queuedWrites());
    }

    /** 청크 읽기는 다른 청크의 밀린 저장을 앞지르고, 그 청크의 저장(도는 중이어도)·기준점은 앞지르지 않는다. */
    @Test
    void read_passesOtherSaves_butNotItsOwnChunk() throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        IoLanes lanes = new IoLanes(pool, 4);
        CountDownLatch gate = new CountDownLatch(1), running = new CountDownLatch(1);
        List<String> order = Collections.synchronizedList(new ArrayList<>());
        lanes.writeLane(0, 0).execute(() -> {   // 도는 중인 저장
            running.countDown();
            try { gate.await(); } catch (InterruptedException e) { throw new RuntimeException(e); }
            order.add("w0");
        });
        assertTrue(running.await(5, TimeUnit.SECONDS));   // 아직 안 돌았으면 뒤에 넣은 읽기가 이것도 앞지른다
        lanes.writeLane(1, 0).execute(() -> order.add("w1"));
        lanes.writeLane(2, 0).execute(() -> order.add("w2"));
        lanes.readLane(0, 0).execute(() -> order.add("r0"));
        lanes.readLane(2, 0).execute(() -> order.add("r2"));
        lanes.readLane(3, 0).execute(() -> order.add("r3"));
        lanes.readLane(4, 0).execute(() -> order.add("r4"));
        lanes.writeLane(3, 0).execute(() -> order.add("w3"));   // r3 뒤에 넣은 같은 청크 저장
        gate.countDown();
        lanes.barrier().get(5, TimeUnit.SECONDS);
        assertEquals(List.of("w0", "r3", "r4", "w1", "w2", "r0", "r2", "w3"), order);
        order.clear();
        lanes.readLane(0, 0).execute(() -> order.add("r0"));   // 저장이 다 끝났으면 센 것도 0 으로 돌아온다
        lanes.barrier().get(5, TimeUnit.SECONDS);
        assertEquals(List.of("r0"), order);
        pool.shutdown();
    }

    @Test
    void read_waitsBehindMarkersAndUnknownTasks() throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        IoLanes lanes = new IoLanes(pool, 1);
        CountDownLatch gate = new CountDownLatch(1);
        List<String> order = Collections.synchronizedList(new ArrayList<>());
        lanes.writeLane(0, 0).execute(() -> {
            try { gate.await(); } catch (InterruptedException e) { throw new RuntimeException(e); }
            order.add("w0");
        });
        lanes.markers(i -> () -> order.add("marker"));
        lanes.readLane(5, 5).execute(() -> order.add("r5"));
        gate.countDown();
        lanes.barrier().get(5, TimeUnit.SECONDS);
        assertEquals(List.of("w0", "marker", "r5"), order);
        pool.shutdown();
    }

    /** 여러 스레드가 섞어 넣어도, 청크마다 읽기는 자기보다 먼저 넣은 저장을 모두 본다. */
    @Test
    void read_alwaysSeesEarlierSavesOfItsChunk() throws Exception {
        var pool = Executors.newFixedThreadPool(4);
        IoLanes lanes = new IoLanes(pool, 2);
        int chunks = 64;
        var disk = new java.util.concurrent.atomic.AtomicIntegerArray(chunks);
        var stale = new java.util.concurrent.atomic.AtomicInteger();
        Thread[] ts = new Thread[4];
        for (int n = 0; n < ts.length; n++) {
            int from = n * chunks / ts.length, to = (n + 1) * chunks / ts.length;
            long seed = n;
            ts[n] = new Thread(() -> {
                java.util.Random r = new java.util.Random(seed);
                int[] last = new int[chunks];
                for (int i = 0; i < 20_000; i++) {
                    int c = r.nextInt(from, to), v = i + 1;
                    if (r.nextInt(3) > 0) {
                        last[c] = v;
                        lanes.writeLane(c, 0).execute(() -> disk.set(c, v));
                    } else {
                        int want = last[c];
                        lanes.readLane(c, 0).execute(() -> { if (disk.get(c) != want) stale.incrementAndGet(); });
                    }
                }
            });
            ts[n].start();
        }
        for (Thread t : ts) t.join();
        lanes.barrier().get(30, TimeUnit.SECONDS);
        assertEquals(0, stale.get());
        pool.shutdown();
    }
}
