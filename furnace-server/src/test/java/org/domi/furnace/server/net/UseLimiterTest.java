// 우클릭 요청 제한의 셈이 Paper checkLimit 과 같은지 — 경계 시각까지.
package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class UseLimiterTest {

    @Test
    void nineInOneWindowThenDropped() {
        UseLimiter l = new UseLimiter();
        for (int i = 0; i < 9; i++) assertTrue(l.allow(1000 + i, 300), (i + 1) + "번째");
        assertFalse(l.allow(1010, 300));
        assertFalse(l.allow(1299, 300), "창은 첫 요청부터 잰다");
        assertTrue(l.allow(1300, 300), "창이 끝나면 다시 받는다");
        for (int i = 0; i < 8; i++) assertTrue(l.allow(1301, 300));
        assertFalse(l.allow(1301, 300));
    }

    /** 사람이 누르고 있을 때(4틱마다)와 빠른 클릭(초당 20번)은 걸리지 않는다. */
    @Test
    void humanSpeedIsNeverDropped() {
        UseLimiter l = new UseLimiter();
        for (int t = 0; t < 10_000; t += 50) assertTrue(l.allow(t, 300));
    }

    @Test
    void zeroTurnsItOff() {
        UseLimiter l = new UseLimiter();
        for (int i = 0; i < 1000; i++) assertTrue(l.allow(5, 0));
    }

    /** Paper 의 두 조건을 그대로 쓴 식과 무작위 시각(뒤로 가는 시계 포함)에서 같은 답. */
    @Test
    void sameAsPaperCondition() {
        Random r = new Random(7);
        UseLimiter l = new UseLimiter();
        long last = -1, now = 1_000_000;
        int count = 0;
        for (int i = 0; i < 200_000; i++) {
            now += r.nextInt(60) - (r.nextInt(500) == 0 ? 400 : 0);
            boolean paper;
            if (last != -1 && now - last < 300 && count++ >= 8) paper = false;
            else {
                if (last == -1 || now - last >= 300) {
                    last = now;
                    count = 0;
                }
                paper = true;
            }
            assertEquals(paper, l.allow(now, 300), "요청 " + i);
        }
    }
}
