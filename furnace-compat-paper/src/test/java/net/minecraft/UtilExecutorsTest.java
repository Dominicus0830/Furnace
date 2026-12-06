package net.minecraft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/** 바닐라(Paper) Util 실행기·IDE 멈춤 보조: 스레드 이름·데몬 여부와 아무 일도 안 하는 멈춤. */
class UtilExecutorsTest {

    @Test
    void ioPoolRunsOnNamedThreads() throws Exception {
        String name = Util.ioPool().submit(() -> Thread.currentThread().getName()).get(10, TimeUnit.SECONDS);
        assertTrue(name.startsWith("IO-Worker-"), name);
        boolean daemon = Util.ioPool().submit(() -> Thread.currentThread().isDaemon()).get(10, TimeUnit.SECONDS);
        assertEquals(false, daemon, "IO-Worker 는 데몬이 아니다");
    }

    @Test
    void nonCriticalPoolIsDaemon() throws Exception {
        String name = Util.nonCriticalIoPool().submit(() -> Thread.currentThread().getName()).get(10, TimeUnit.SECONDS);
        assertTrue(name.startsWith("Download-"), name);
        assertTrue(Util.nonCriticalIoPool().submit(() -> Thread.currentThread().isDaemon()).get(10, TimeUnit.SECONDS));
    }

    @Test
    void backgroundExecutorRunsTasks() throws Exception {
        // 일꾼 수가 0 이하면 호출 스레드에서 바로, 아니면 "Worker-Main-n" 데몬 스레드에서
        String name = Util.backgroundExecutor().submit(() -> Thread.currentThread().getName()).get(10, TimeUnit.SECONDS);
        assertTrue(name.startsWith("Worker-Main-") || name.equals(Thread.currentThread().getName()), name);
    }

    @Test
    void ideHelpersDoNothingOnAServer() {
        IllegalStateException e = new IllegalStateException("x");
        assertSame(e, Util.pauseInIde(e));
        Util.logAndPauseIfInIde("message");
        Util.logAndPauseIfInIde("message", e);
        Util.onThreadException(Thread.currentThread(), e);
    }
}
