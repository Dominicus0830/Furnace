// 뒤에서 도는 스레드의 나이스 값 낮추기: 고른 스레드만 낮추고, 켜지 않았으면 아무 일도 하지 않으며, ForkJoin 일꾼이 기본 일꾼과 같게 돈다.
package org.domi.furnace.server.sched;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ForkJoinPool;
import org.junit.jupiter.api.Test;

class BackgroundPriorityTest {

    @Test
    void lowersOnlyTheGivenThread() throws Exception {
        assumeTrue(Files.isDirectory(Path.of("/proc/self/task")) && Files.isExecutable(Path.of("/usr/bin/renice")), "리눅스 + renice 에서만");
        CountDownLatch end = new CountDownLatch(1);
        CompletableFuture<Long> tid = new CompletableFuture<>();
        Thread t = new Thread(() -> {
            tid.complete(BackgroundPriority.currentThreadId());
            try {
                end.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        t.start();
        long id = tid.get(), me = BackgroundPriority.currentThreadId();
        int mine = BackgroundPriority.nice(me);
        assertTrue(id > 0 && id != me);
        assumeTrue(BackgroundPriority.nice(id) < BackgroundPriority.NICE, "시험 프로세스가 이미 낮다");
        assumeTrue(BackgroundPriority.nice(id) < BackgroundPriority.SUPPORT_NICE, "시험 프로세스가 이미 낮다");
        assertTrue(BackgroundPriority.lower(List.of(id), BackgroundPriority.SUPPORT_NICE));
        assertEquals(BackgroundPriority.SUPPORT_NICE, BackgroundPriority.nice(id));
        assertTrue(BackgroundPriority.lower(List.of(id), BackgroundPriority.NICE));
        assertEquals(BackgroundPriority.NICE, BackgroundPriority.nice(id));
        assertTrue(BackgroundPriority.lower(List.of(id), BackgroundPriority.SUPPORT_NICE), "이미 더 낮으면 건드리지 않는다");
        assertEquals(BackgroundPriority.NICE, BackgroundPriority.nice(id));
        assertEquals(mine, BackgroundPriority.nice(me));
        end.countDown();
        t.join();
        assertTrue(BackgroundPriority.lower(List.of(id), BackgroundPriority.NICE), "끝난 스레드는 실패로 치지 않는다");
    }

    /** enable 을 부르지 않은 곳(시험·도구)에서는 그대로다. 일꾼은 기본 공장과 같은 클래스 로더·데몬에 낮은 자바 우선순위. */
    @Test
    void workersRunAndStayUntouchedWhenNotEnabled() throws Exception {
        ForkJoinPool pool = new ForkJoinPool(2, BackgroundPriority.forkJoinFactory(), null, false);
        try {
            int before = BackgroundPriority.nice(BackgroundPriority.currentThreadId());
            pool.submit(() -> {
                Thread w = Thread.currentThread();
                assertTrue(w.isDaemon());
                assertEquals(Thread.MIN_PRIORITY, w.getPriority());
                assertSame(ClassLoader.getSystemClassLoader(), w.getContextClassLoader());
                assertEquals(before, BackgroundPriority.nice(BackgroundPriority.currentThreadId()));
            }).get();
        } finally {
            pool.shutdown();
        }
    }
}
