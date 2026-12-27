package io.papermc.paper.util;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** 손으로 채운 Paper 도우미: Paper 1.20.1 과 같은 이름·우선순위·기본 동작. */
class PaperUtilFillsTest {

    @Test
    void workerThreadIsNumberedDaemonLikePaper() {
        ServerWorkerThread first = new ServerWorkerThread(() -> {}, "Main", -1);
        ServerWorkerThread second = new ServerWorkerThread(() -> {}, "Main", 1);
        assertTrue(first.getName().startsWith("Worker-Main-"));
        int a = Integer.parseInt(first.getName().substring("Worker-Main-".length()));
        assertEquals("Worker-Main-" + (a + 1), second.getName());
        assertTrue(first.isDaemon());
        assertEquals(Thread.NORM_PRIORITY - 1, first.getPriority());
        assertEquals(Thread.NORM_PRIORITY + 1, second.getPriority());
    }

    @Test
    void softThreadCheckIsOffUnlessStrict() {
        assertDoesNotThrow(() -> TickThread.softEnsureTickThread("시험"));
    }
}
