package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.channel.DefaultEventLoop;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** region 차례 동안 네트워크 루프 깨우기를 모아도 작업이 빠지거나 순서가 바뀌지 않는지. */
class LoopWakesTest {
    /** 깨운 횟수(바깥 스레드가 곧바로 돌리라고 넣은 작업 수)를 세는 루프. */
    private static final class CountingLoop extends DefaultEventLoop {
        final AtomicInteger wakes = new AtomicInteger();

        @Override
        public void execute(Runnable task) {
            if (!inEventLoop()) wakes.incrementAndGet();
            super.execute(task);
        }
    }

    private final CountingLoop loop = new CountingLoop();

    @AfterEach
    void stop() { loop.shutdownGracefully(0, 1, TimeUnit.SECONDS); }

    private void settle() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        loop.execute(done::countDown);
        assertTrue(done.await(5, TimeUnit.SECONDS));
    }

    @Test
    void autoThreadCountStopsGrowingWithCores() {
        assertEquals(2, NetworkServer.ioThreads(0, 1));
        assertEquals(8, NetworkServer.ioThreads(0, 4));
        assertEquals(8, NetworkServer.ioThreads(0, 32));
        assertEquals(64, NetworkServer.ioThreads(64, 32));   // 적어 둔 값은 그대로
        assertEquals(1, NetworkServer.ioThreads(1, 32));
    }

    @Test
    void outsideTurnWakesEveryTime() throws Exception {
        for (int i = 0; i < 10; i++) LoopWakes.execute(loop, () -> {});
        assertEquals(10, loop.wakes.get());
        settle();
    }

    @Test
    void turnRunsEverythingInOrderWithFewWakes() throws Exception {
        List<Integer> ran = Collections.synchronizedList(new ArrayList<>());
        LoopWakes.begin();
        long start = System.nanoTime();
        try {
            for (int i = 0; i < 1000; i++) {
                int n = i;
                LoopWakes.execute(loop, () -> ran.add(n));
            }
        } finally {
            LoopWakes.end();
        }
        long holds = (System.nanoTime() - start) / LoopWakes.HOLD_NANOS;
        assertTrue(loop.wakes.get() <= holds + 1, loop.wakes + " wakes in " + holds + " holds");
        settle();
        List<Integer> want = new ArrayList<>();
        for (int i = 0; i < 1000; i++) want.add(i);
        assertEquals(want, ran);
    }

    @Test
    void directTaskKeepsItsPlaceAmongHeldOnes() throws Exception {
        List<String> ran = Collections.synchronizedList(new ArrayList<>());
        LoopWakes.begin();
        try {
            LoopWakes.execute(loop, () -> ran.add("held 1"));
            Thread other = new Thread(() -> loop.execute(() -> ran.add("direct")));
            other.start();
            other.join();
            LoopWakes.execute(loop, () -> ran.add("held 2"));
        } finally {
            LoopWakes.end();
        }
        settle();
        assertEquals(List.of("held 1", "direct", "held 2"), ran);
    }

    @Test
    void waitingThreadWakesFirst() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        LoopWakes.begin();
        try {
            LoopWakes.execute(loop, done::countDown);
            LoopWakes.beforeWait();
            assertTrue(done.await(5, TimeUnit.SECONDS), "held task never ran while the turn waited");
        } finally {
            LoopWakes.end();
        }
    }

    @Test
    void innerTurnDoesNotStopTheOuterOne() throws Exception {
        LoopWakes.begin();
        try {
            LoopWakes.begin();
            LoopWakes.execute(loop, () -> {});
            LoopWakes.end();
            int before = loop.wakes.get();
            assertEquals(1, before);
            LoopWakes.execute(loop, () -> {});
            LoopWakes.poll();
            assertTrue(loop.wakes.get() <= before + 1);
        } finally {
            LoopWakes.end();
        }
        assertEquals(2, loop.wakes.get());
        settle();
    }

    @Test
    void closedLoopIsIgnoredWhenWaking() throws Exception {
        LoopWakes.begin();
        LoopWakes.execute(loop, () -> {});
        loop.shutdownGracefully(0, 1, TimeUnit.SECONDS).sync();
        assertTrue(loop.isTerminated());
        LoopWakes.end();
    }
}
