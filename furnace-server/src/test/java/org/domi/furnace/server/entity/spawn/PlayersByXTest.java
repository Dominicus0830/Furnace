// x 순으로 옮겨 둔 플레이어 자리: 모두 견준 것과 같은 사람을 찾는지(딱 128 블록, NaN, 겹친 자리 포함).
package org.domi.furnace.server.entity.spawn;

import static org.junit.jupiter.api.Assertions.*;

import java.util.SplittableRandom;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

public class PlayersByXTest {

    @Test
    void findsTheSamePlayersAsCheckingEveryone() {
        SplittableRandom r = new SplittableRandom(3);
        int hits = 0, misses = 0;
        for (int round = 0; round < 400; round++) {
            int all = r.nextInt(0, 120), n = 0;
            double[] x = new double[all], z = new double[all];
            int[] index = new int[all];
            for (int i = 0; i < all; i++) {
                x[i] = r.nextInt(5) == 0 ? r.nextInt(-20, 20) * 16 + 8 : r.nextDouble(-400, 400);   // 청크 가운데에서 딱 128 블록인 자리도
                z[i] = r.nextInt(5) == 0 ? r.nextInt(-20, 20) * 16 + 8 : r.nextDouble(-400, 400);
                if (r.nextInt(40) == 0) x[i] = Double.NaN;
                if (r.nextInt(6) != 0) index[n++] = i;   // 나머지는 관전자
            }
            PlayersByX by = new PlayersByX(index, n, x, z);
            for (int probe = 0; probe < 30; probe++) {
                double mx = r.nextInt(-30, 30) * 16 + 8, mz = r.nextInt(-30, 30) * 16 + 8;
                TreeSet<Integer> want = new TreeSet<>(), got = new TreeSet<>();
                for (int k = 0; k < n; k++) {
                    int i = index[k];
                    double dx = x[i] - mx, dz = z[i] - mz;
                    if (dx * dx + dz * dz < 16384.0) want.add(i);
                }
                for (int k = by.from(mx, 128.0); by.until(k, mx, 128.0); k++) {
                    if (!by.within(k, mx, mz, 128.0)) continue;
                    int i = by.index(k);
                    assertTrue(got.add(i));
                    assertEquals((int) Math.floor(x[i]) >> 4, by.chunkX(k));
                    assertEquals((int) Math.floor(z[i]) >> 4, by.chunkZ(k));
                }
                assertEquals(want, got);
                if (want.isEmpty()) misses++;
                else hits++;
            }
        }
        assertTrue(hits > 1000 && misses > 100, hits + "/" + misses);
    }
}
