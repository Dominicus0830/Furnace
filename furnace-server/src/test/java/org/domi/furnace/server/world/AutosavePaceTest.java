// 자동 저장 속도: 여러 region 이 함께 불러도 월드 전체가 정한 속도로만 지나가고, 청크가 많으면 정한 시간 안에 끝나게 빨라진다
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class AutosavePaceTest {

    private static final long TICK = 50_000_000L;

    /** ticks 틱 동안 region 60개가 틱마다 되는 만큼 저장할 때 지나간 수. */
    private static int saved(int loaded, int autosaveTicks, long start, int ticks) {
        AutosavePace pace = new AutosavePace(start);
        int n = 0;
        for (int t = 0; t < ticks; t++)
            for (int region = 0; region < 60; region++)
                while (pace.take(start + t * TICK, loaded, autosaveTicks)) n++;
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

    @Test
    void idleTimeDoesNotPileUpAndClockWrapIsFine() {
        long now = Long.MAX_VALUE - TICK;   // nanoTime 은 넘칠 수 있다
        AutosavePace pace = new AutosavePace(now);
        now += 600_000_000_000L;            // 10분 쉰 뒤
        int n = 0;
        while (pace.take(now, 100, 6000)) n++;
        assertEquals(AutosavePace.MIN_PER_SECOND / 10 + 1, n);   // 2틱 치와 지금 것 하나
    }
}
