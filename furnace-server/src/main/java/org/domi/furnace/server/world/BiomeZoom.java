// 바닐라 BiomeManager.getBiome 의 좌표 고르기 — 블록 좌표 → 인접 quart 8개 중 시드 지터 거리가 가장 가까운 quart.
// (SurfaceSystem·FeatureWorldView 와 같은 알고리즘. 게임플레이의 바이옴 질의 — 위치 조건 등 — 는 이 값을 쓴다.)
package org.domi.furnace.server.world;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.biome.BiomeManager")
public final class BiomeZoom {
    private BiomeZoom() {}

    /** BiomeManager.obfuscateSeed: SHA-256(시드, little-endian long) 앞 8바이트를 little-endian long 으로. 비싸니 시드마다 한 번만 계산해 둘 것. */
    public static long obfuscateSeed(long seed) {
        try {
            byte[] in = java.nio.ByteBuffer.allocate(8).order(java.nio.ByteOrder.LITTLE_ENDIAN).putLong(seed).array();
            byte[] h = java.security.MessageDigest.getInstance("SHA-256").digest(in);
            return java.nio.ByteBuffer.wrap(h, 0, 8).order(java.nio.ByteOrder.LITTLE_ENDIAN).getLong();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** @param zoomSeed BiomeManager.obfuscateSeed(월드 시드) @return {quartX, quartY, quartZ} */
    public static int[] quart(long zoomSeed, int blockX, int blockY, int blockZ) {
        int x = blockX - 2, y = blockY - 2, z = blockZ - 2;
        int qx = x >> 2, qy = y >> 2, qz = z >> 2;
        double fx = (x & 3) / 4.0, fy = (y & 3) / 4.0, fz = (z & 3) / 4.0;
        // 지터는 축마다 ±0.45 를 넘지 않아 모서리마다 거리의 아래끝을 미리 안다 — 가장 가까울 모서리부터 재고, 아래끝이 이미 그보다 먼 모서리는
        // 재지 않는다. 답은 바닐라와 같다: 거리가 가장 작은 모서리, 같으면 번호가 앞선 것(바닐라는 0 부터 재며 더 작을 때만 바꾼다).
        int best = (x & 2) << 1 | y & 2 | (z & 2) >> 1;
        double bestDistance = distance(zoomSeed, best, qx, qy, qz, fx, fy, fz);
        int first = best;
        for (int i = 0; i < 8; i++) {
            if (i == first || nearest(i & 4, x) + nearest(i & 2, y) + nearest(i & 1, z) > bestDistance) continue;
            double d = distance(zoomSeed, i, qx, qy, qz, fx, fy, fz);
            if (bestDistance > d || bestDistance == d && i < best) {
                best = i;
                bestDistance = d;
            }
        }
        return new int[]{(best & 4) == 0 ? qx : qx + 1, (best & 2) == 0 ? qy : qy + 1, (best & 1) == 0 ? qz : qz + 1};
    }

    private static double distance(long seed, int corner, int qx, int qy, int qz, double fx, double fy, double fz) {
        boolean x0 = (corner & 4) == 0, y0 = (corner & 2) == 0, z0 = (corner & 1) == 0;
        return fiddledDistance(seed, x0 ? qx : qx + 1, y0 ? qy : qy + 1, z0 ? qz : qz + 1,
                x0 ? fx : fx - 1.0, y0 ? fy : fy - 1.0, z0 ? fz : fz - 1.0);
    }

    /** 한 축에서 지터가 가장 가깝게 해도 남는 거리의 제곱(모서리가 k/4 칸 떨어졌을 때 max(0, k/4 - 0.45)²). 반올림 몫으로 아주 조금 작게 둔다. */
    private static final double[] NEAREST = {0.0, 0.0, 0.0025 - 1e-9, 0.09 - 1e-9, 0.3025 - 1e-9};

    private static double nearest(int far, int block) { return NEAREST[far == 0 ? block & 3 : 4 - (block & 3)]; }

    private static double fiddledDistance(long seed, int x, int y, int z, double dx, double dy, double dz) {
        long m = next(seed, x);
        m = next(m, y);
        m = next(m, z);
        m = next(m, x);
        m = next(m, y);
        m = next(m, z);
        double xf = fiddle(m);
        m = next(m, seed);
        double yf = fiddle(m);
        m = next(m, seed);
        double zf = fiddle(m);
        return sq(dz + zf) + sq(dy + yf) + sq(dx + xf);
    }

    private static long next(long seed, long salt) {
        seed *= seed * 6364136223846793005L + 1442695040888963407L;
        return seed + salt;
    }

    private static double fiddle(long seed) { return ((double) Math.floorMod(seed >> 24, 1024) / 1024.0 - 0.5) * 0.9; }

    private static double sq(double v) { return v * v; }
}
