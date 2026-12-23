// 티켓 격자는 플레이어마다 거리를 재는 것과 같은 답을 준다. 너무 흩어지면 만들지 않는다.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Random;
import org.junit.jupiter.api.Test;

class TicketCoverTest {

    @Test
    void sameAsDistanceCheck() {
        Random r = new Random(11);
        TicketCover c = new TicketCover();   // 하나를 계속 다시 쓴다(region 처럼)
        for (int round = 0; round < 400; round++) {
            int n = r.nextInt(12), range = 4 + r.nextInt(31), span = 1 + r.nextInt(120);
            int ox = r.nextInt(-2000, 2000), oz = r.nextInt(-2000, 2000);
            int[] xs = new int[n], zs = new int[n];
            c.reset();
            for (int i = 0; i < n; i++) c.add(xs[i] = ox + r.nextInt(-span, span), zs[i] = oz + r.nextInt(-span, span));
            assertTrue(c.paint(range));
            for (int q = 0; q < 1500; q++) {
                int cx = ox + r.nextInt(-span - 40, span + 40), cz = oz + r.nextInt(-span - 40, span + 40);
                boolean want = false;
                for (int i = 0; i < n; i++) want |= Math.max(Math.abs(xs[i] - cx), Math.abs(zs[i] - cz)) <= range;
                assertEquals(want, c.covers(cx, cz));
            }
        }
    }

    @Test
    void farApartFallsBack() {
        TicketCover c = new TicketCover();
        c.add(0, 0);
        c.add(1_875_000, -1_875_000);
        assertFalse(c.paint(12));
        c.reset();
        c.add(1_875_000, -1_875_000);
        assertTrue(c.paint(12));
        assertTrue(c.covers(1_875_012, -1_875_012));
        assertFalse(c.covers(1_875_013, -1_875_000));
        assertFalse(c.covers(0, 0));
    }
}
