// 자동 저장 속도: 여러 region 이 함께 불러도 월드 전체가 정한 속도로만 지나가고, 청크가 많으면 정한 시간 안에 끝나게 빨라진다
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class AutosavePaceTest {

    private static final long TICK = 50_000_000L;

    /** ticks 틱 동안 region 60개가 틱마다 되는 만큼 저장할 때 지나간 수. */
    private static int saved(int loaded, int autosaveTicks, long start, int ticks) { return saved(loaded, autosaveTicks, start, ticks, false); }

    private static int saved(int loaded, int autosaveTicks, long start, int ticks, boolean filling) {
        AutosavePace pace = new AutosavePace(start);
        int n = 0;
        for (int t = 0; t < ticks; t++)
            for (int region = 0; region < 60; region++)
                while (pace.take(start + t * TICK, loaded, autosaveTicks, 0, filling)) n++;
        return n;
    }

    @Test
    void manyRegionsShareOneRate() {
        int n = saved(8_000, 6000, 12345L, 200);   // 10초
        assertTrue(n <= AutosavePace.MIN_PER_SECOND * 10 + 1, "10초에 " + n);
        assertTrue(n >= AutosavePace.MIN_PER_SECOND * 9, "10초에 " + n);
    }

    @Test
    void largeWorldStillFinishesWithinAMinute() {
        assertTrue(saved(60_000, 6000, 0, 1210) >= 60_000);
    }

    @Test
    void shortIntervalFinishesWithinAQuarterOfIt() {
        assertTrue(saved(8_000, 400, 0, 105) >= 8_000);
    }

    /** 힙이 많이 찼으면 천천히 — 그래도 다음 자동 저장이 시작되기 전에 끝나고, 청크가 적은 서버의 속도는 그대로다. */
    @Test
    void fillingHeapSpreadsTheSaveButStillFinishesInTime() {
        int minute = saved(130_000, 6000, 0, 1200, true);
        assertTrue(minute < 40_000, "1분에 " + minute);
        assertTrue(saved(130_000, 6000, 0, 4600, true) >= 130_000);
        assertEquals(saved(8_000, 6000, 0, 200, false), saved(8_000, 6000, 0, 200, true));
    }

    @Test
    void idleTimeDoesNotPileUpAndClockWrapIsFine() {
        long now = Long.MAX_VALUE - TICK;   // nanoTime 은 넘칠 수 있다
        AutosavePace pace = new AutosavePace(now);
        now += 600_000_000_000L;            // 10분 쉰 뒤
        int n = 0;
        while (pace.take(now, 100, 6000, 0, false)) n++;
        assertEquals(AutosavePace.MIN_PER_SECOND / 10 + 1, n);   // 2틱 치와 지금 것 하나
    }

    @Test
    void waitsWhileTheWriteQueueIsLongButNeverStops() {
        AutosavePace pace = new AutosavePace(0);
        int full = 0, open = 0;
        for (int t = 0; t < 200; t++)   // 10초: 저장 줄이 줄지 않는다
            for (int region = 0; region < 60; region++)
                while (pace.take(t * TICK, 130_000, 6000, AutosavePace.QUEUE, false)) full++;
        assertTrue(full >= 90 && full <= 200, "10초에 " + full);
        for (int t = 200; t < 220; t++)   // 1초: 줄이 비면 곧바로 제 속도로
            for (int region = 0; region < 60; region++)
                while (pace.take(t * TICK, 130_000, 6000, AutosavePace.QUEUE - 1, false)) open++;
        assertTrue(open >= 2_000, "1초에 " + open);
    }
}
