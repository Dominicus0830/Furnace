package org.domi.furnace.server.sched;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 스레드 배분표: 자동값과 적어 둔 값. */
class ThreadPlanTest {
    @TempDir Path dir;

    private ThreadPlan load(String text, int cores) throws Exception {
        Path f = dir.resolve("furnace.properties");
        Files.writeString(f, text);
        return ThreadPlan.load(f, cores, cores, 4);
    }

    @Test
    void autoFollowsCoresExceptWaitingWork() {
        assertEquals(new ThreadPlan(1, 1, 2, 1, 2, 1, 4, 1, 1), ThreadPlan.auto(1));
        assertEquals(new ThreadPlan(2, 2, 4, 2, 2, 2, 4, 1, 1), ThreadPlan.auto(2));
        assertEquals(new ThreadPlan(4, 4, 8, 3, 4, 4, 4, 2, 1), ThreadPlan.auto(4));
        assertEquals(new ThreadPlan(32, 32, 8, 31, 32, 32, 4, 16, 4), ThreadPlan.auto(32));
    }

    @Test
    void writtenValuesWin() {
        ThreadPlan p = ThreadPlan.resolve(32, 6, 7, 64, 10, 5);
        assertEquals(6, p.region());
        assertEquals(7, p.disk());
        assertEquals(64, p.network());
        assertEquals(10, p.generate());
        assertEquals(11, p.generateAhead());
        assertEquals(5, p.chunkPrepare());
    }

    @Test
    void readsKeysAndTreatsZeroAsAutomatic() throws Exception {
        assertEquals(ThreadPlan.auto(8), load("", 8));
        assertEquals(ThreadPlan.auto(8), load("gen-threads=0\nchunk-threads=\n", 8));
        ThreadPlan p = load("gen-threads=3\nchunk-threads=2\n", 8);
        assertEquals(3, p.generate());
        assertEquals(2, p.chunkPrepare());
        assertThrows(IllegalArgumentException.class, () -> load("gen-threads=many", 8));
        assertThrows(IllegalArgumentException.class, () -> load("chunk-threads=-1", 8));
    }

    @Test
    void dimensionsShareOneGenerationPool() {
        assertSame(ThreadPlan.generatePool(), ThreadPlan.generatePool());
        assertEquals(ThreadPlan.current().generate(), ThreadPlan.generatePool().getParallelism());
    }
}
