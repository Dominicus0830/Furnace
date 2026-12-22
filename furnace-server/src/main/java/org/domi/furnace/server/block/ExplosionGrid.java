// 폭발 하나가 읽는 둘레 32³ 칸(센 폭발은 64³)의 "공기 아님" 비트판(결과는 그대로, 읽기만 빠르게). 폭발 광선(1352개 × 최대 24걸음)과 가림 광선(대상마다 27개 이상)이
// 칸마다 청크·팔레트를 따라가지 않고 비트 하나를 본다. 공기 칸은 바닐라에서도 두 광선 모두에 아무 일도 하지 않으므로(저항 없음·충돌 모양 없음)
// 비트가 0 이면 건너뛰고, 1 이면 부른 쪽이 원래 길(블록 상태·모양)로 그 칸을 본다.
// 비트는 구역(ChunkSection)이 들고 있는 것을 모은다. 레벨마다 크기별로 하나를 돌려 쓰고(ChunkLevel.takeExplosionGrid), 폭발 안의 폭발(엔드 수정)은 새 것을 쓴다.
package org.domi.furnace.server.block;

import java.util.Arrays;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.world.ChunkColumn;

final class ExplosionGrid {
    /** 한 변의 칸 수 = 1 << shift(5 또는 6), 가운데 칸 = size / 2. */
    final int shift, size, center;

    /** 칸 (0,0,0) 의 월드 좌표. */
    int ox, oy, oz;
    /** [y << shift | z] 의 비트 x = 공기가 아니다. */
    final long[] rows;
    /** rows 가 모두 0. */
    private boolean allAir;
    /** 누적합 범위([lo, hi) — 폭발 반경의 두 배 + 2칸) 안이 모두 공기. */
    private boolean nearAir;
    /** 광선 계산이 들른 칸(rows 와 같은 배치). */
    final long[] visited;
    /** 이번 폭발에서 저항을 읽은 칸(known 비트)과 그 값. */
    final long[] known;
    final float[] resistance;
    /** 광선 1352개의 세기와 지금 자리. */
    final float[] floats = new float[1352];
    final double[] px = new double[1352], py = new double[1352], pz = new double[1352];
    /** 폭발에 휘말릴 엔티티(훑기 전에 떠 둔 목록). */
    Entity[] targets = new Entity[64];

    /** 공기 아닌 칸 수의 3차원 누적합([lo, hi) 안, 축마다 N+1). 필요할 때 만든다. */
    private int[] sums = new int[0];
    private int lo, hi;
    private boolean summed;

    ExplosionGrid(boolean big) {
        shift = big ? 6 : 5;
        size = 1 << shift;
        center = size >> 1;
        rows = new long[size * size];
        visited = new long[size * size];
        known = new long[size * size];
        resistance = new float[size * size * size];
    }

    /** 가운데 칸이 (cx, cy, cz) 인 둘레를 다시 읽는다. reach 는 누적합이 덮을 반폭(칸). */
    void load(ChunkLevel level, int cx, int cy, int cz, int reach) {
        ox = cx - center;
        oy = cy - center;
        oz = cz - center;
        lo = Math.max(0, center - reach);
        hi = Math.min(size, center + reach + 1);
        summed = false;
        reload(level);
    }

    /** 같은 자리를 다시 읽는다(그 사이 블록이 바뀌었을 수 있을 때). */
    void reload(ChunkLevel level) {
        if (!allAir) Arrays.fill(rows, 0);
        summed = false;
        boolean any = false;
        int minY = level.minBuildHeight(), maxY = level.maxBuildHeight();
        for (int sz = oz >> 4; sz <= oz + size - 1 >> 4; sz++) {
            for (int sx = ox >> 4; sx <= ox + size - 1 >> 4; sx++) {
                ChunkColumn col = level.chunk(sx, sz);
                if (col == null) continue;   // 안 올라온 청크는 void_air
                for (int sy = Math.max(oy, minY) >> 4; sy <= Math.min(oy + size, maxY) - 1 >> 4; sy++) {
                    long[] bits = col.nonAirBits(sy);
                    if (bits == null) continue;   // 공기뿐
                    any |= copy(bits, (sx << 4) - ox, (sy << 4) - oy, (sz << 4) - oz);
                }
            }
        }
        allAir = !any;
        nearAir = true;
        if (any) {
            long mask = -1L << lo & -1L >>> 64 - hi, or = 0;
            for (int y = lo; y < hi; y++) for (int z = lo; z < hi; z++) or |= rows[y << shift | z];
            nearAir = (or & mask) == 0;
        }
        stamp = stamp(level);
    }

    private long stamp;

    /** 둘레 구역들의 바뀜 표를 섞은 값. */
    private long stamp(ChunkLevel level) {
        long h = 0;
        int minY = level.minBuildHeight(), maxY = level.maxBuildHeight();
        for (int sz = oz >> 4; sz <= oz + size - 1 >> 4; sz++) {
            for (int sx = ox >> 4; sx <= ox + size - 1 >> 4; sx++) {
                ChunkColumn col = level.chunk(sx, sz);
                for (int sy = Math.max(oy, minY) >> 4; sy <= Math.min(oy + size, maxY) - 1 >> 4; sy++) h = h * 0x9E3779B97F4A7C15L + (col == null ? 0 : col.sectionStamp(sy));
            }
        }
        return h;
    }

    /** 읽은 뒤 둘레 블록이 바뀌었으면 다시 읽는다(피해 이벤트 처리기·휘말린 엔드 수정이 블록을 바꿀 수 있다). 바뀌었으면 참. */
    boolean refresh(ChunkLevel level) {
        if (stamp == stamp(level)) return false;
        reload(level);
        return true;
    }

    /** 구역 비트(y*256+z*16+x)를 격자의 (dx, dy, dz) 자리에 얹는다. */
    private boolean copy(long[] bits, int dx, int dy, int dz) {
        long any = 0;
        for (int y = Math.max(0, -dy), y1 = Math.min(16, size - dy); y < y1; y++) {
            for (int z = Math.max(0, -dz), z1 = Math.min(16, size - dz); z < z1; z++) {
                long row = bits[y << 2 | z >> 2] >>> ((z & 3) << 4) & 0xFFFF;
                if (row == 0) continue;
                row = dx >= 0 ? row << dx : row >>> -dx;
                if (size == 32) row &= 0xFFFFFFFFL;
                rows[y + dy << shift | z + dz] |= row;
                any |= row;
            }
        }
        return any != 0;
    }

    boolean nearAir() { return nearAir; }

    /** 가운데가 (x, y, z) 에서 r 안인 칸을 모두 visited 에 표시한다. */
    void markBall(double x, double y, double z, double r) {
        for (int cy = floor(y - r); cy <= y + r; cy++) {
            double dy = cy + 0.5 - y;
            for (int cz = floor(z - r); cz <= z + r; cz++) {
                double dz = cz + 0.5 - z, left = r * r - dy * dy - dz * dz;
                if (left < 0.0) continue;
                double half = Math.sqrt(left);
                int x0 = -floor(half + 0.5 - x) - ox, x1 = floor(x + half - 0.5) - ox;   // 올림(x - half - 0.5), 내림(x + half - 0.5)
                if (x0 <= x1) visited[cy - oy << shift | cz - oz] |= -1L << x0 & -1L >>> 63 - x1;
            }
        }
    }

    /** 줄 번호(y << shift | z)와 x 가 가리키는 칸의 월드 좌표. */
    Pos pos(int row, int x) { return new Pos(ox + x, oy + (row >> shift), oz + (row & size - 1)); }

    /** 월드 상자가 격자 안에 다 드는가(칸 하나 여유). */
    boolean covers(double x0, double y0, double z0, double x1, double y1, double z1) {
        return x0 >= ox + 1 && y0 >= oy + 1 && z0 >= oz + 1 && x1 < ox + size - 1 && y1 < oy + size - 1 && z1 < oz + size - 1;
    }

    /**
     * covers 인 월드 상자가 걸치는 칸이 모두 공기라고 확신하는가(거짓이면 모름). 광선이 지나는 칸은 두 끝점 상자 안이다 — 끝점을 1e-7 배 늘이고
     * 반올림이 더해지므로 1e-4 넓혀 본다.
     */
    boolean airBox(double x0, double y0, double z0, double x1, double y1, double z1) {
        int ax = floor(x0 - 1.0E-4) - ox, ay = floor(y0 - 1.0E-4) - oy, az = floor(z0 - 1.0E-4) - oz;
        int bx = floor(x1 + 1.0E-4) - ox + 1, by = floor(y1 + 1.0E-4) - oy + 1, bz = floor(z1 + 1.0E-4) - oz + 1;
        if (ax < lo || ay < lo || az < lo || bx > hi || by > hi || bz > hi) return false;
        if (nearAir) return true;
        if (!summed) sum();
        int n = hi - lo + 1;
        ax -= lo; bx -= lo;
        int y0z0 = ((ay - lo) * n + az - lo) * n, y0z1 = ((ay - lo) * n + bz - lo) * n, y1z0 = ((by - lo) * n + az - lo) * n, y1z1 = ((by - lo) * n + bz - lo) * n;
        int[] s = sums;
        return s[y1z1 + bx] - s[y1z1 + ax] - s[y1z0 + bx] + s[y1z0 + ax] - s[y0z1 + bx] + s[y0z1 + ax] + s[y0z0 + bx] - s[y0z0 + ax] == 0;
    }

    private void sum() {
        int n = hi - lo + 1, len = n * n * n;
        if (sums.length < len) sums = new int[len];
        else Arrays.fill(sums, 0, n * n, 0);
        int[] s = sums;
        for (int y = 1; y < n; y++) {
            int base = y * n * n, below = base - n * n;
            Arrays.fill(s, base, base + n, 0);
            for (int z = 1; z < n; z++) {
                long row = rows[y - 1 + lo << shift | z - 1 + lo] >>> lo;
                int at = base + z * n, back = at - n, down = below + z * n, downBack = down - n;
                int run = 0;
                s[at] = 0;
                for (int x = 1; x < n; x++, row >>>= 1) {
                    run += (int) row & 1;
                    s[at + x] = run + s[back + x] + s[down + x] - s[downBack + x];
                }
            }
        }
        summed = true;
    }

    static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }
}
