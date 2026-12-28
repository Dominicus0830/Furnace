// BiomeZoom.quart 는 먼 모서리를 재지 않고 건너뛴다 — 여덟 모서리를 모두 재는 바닐라 식(BiomeManager.getBiome)과 언제나 같은 칸을 골라야 한다.
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class BiomeZoomTest {

    /** 바닐라 BiomeManager.getBiome 의 모양 그대로(여덟 모서리 모두, 0 부터, 더 작을 때만 바꾼다). */
    private static int[] all(long seed, int bx, int by, int bz) {
        int x = bx - 2, y = by - 2, z = bz - 2, qx = x >> 2, qy = y >> 2, qz = z >> 2, best = 0;
        double fx = (x & 3) / 4.0, fy = (y & 3) / 4.0, fz = (z & 3) / 4.0, min = Double.POSITIVE_INFINITY;
        for (int i = 0; i < 8; i++) {
            boolean x0 = (i & 4) == 0, y0 = (i & 2) == 0, z0 = (i & 1) == 0;
            double d = distance(seed, x0 ? qx : qx + 1, y0 ? qy : qy + 1, z0 ? qz : qz + 1, x0 ? fx : fx - 1.0, y0 ? fy : fy - 1.0, z0 ? fz : fz - 1.0);
            if (min > d) {
                best = i;
                min = d;
            }
        }
        return new int[]{(best & 4) == 0 ? qx : qx + 1, (best & 2) == 0 ? qy : qy + 1, (best & 1) == 0 ? qz : qz + 1};
    }

    private static double distance(long seed, int x, int y, int z, double dx, double dy, double dz) {
        long m = seed;
        for (int salt : new int[]{x, y, z, x, y, z}) m = next(m, salt);
        double a = fiddle(m);
        m = next(m, seed);
        double b = fiddle(m);
        m = next(m, seed);
        double c = fiddle(m);
        return (dz + c) * (dz + c) + (dy + b) * (dy + b) + (dx + a) * (dx + a);
    }

    private static long next(long seed, long salt) { return seed * (seed * 6364136223846793005L + 1442695040888963407L) + salt; }

    private static double fiddle(long seed) { return ((double) Math.floorMod(seed >> 24, 1024) / 1024.0 - 0.5) * 0.9; }

    @Test
    void skippingFarCorners_picksTheSameQuart() {
        var r = new SplittableRandom(20261228);
        for (int n = 0; n < 40; n++) {
            long seed = r.nextLong();
            for (int k = 0; k < 20_000; k++) {
                int x = r.nextInt(-30_000_000, 30_000_000), y = r.nextInt(-64, 320), z = r.nextInt(-30_000_000, 30_000_000);
                assertArrayEquals(all(seed, x, y, z), BiomeZoom.quart(seed, x, y, z), () -> seed + " @ " + x + " " + y + " " + z);
            }
        }
    }
}
