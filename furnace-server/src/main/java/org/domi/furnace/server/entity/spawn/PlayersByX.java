// 플레이어 자리를 x 순으로 옮겨 둔 것. 청크·몹마다 "128 블록 안의 플레이어"를 물을 때 x 가 가까운 사람만 보게 한다(사람 수 × 청크·몹 수만큼 플레이어 객체를 읽지 않게).
package org.domi.furnace.server.entity.spawn;

import java.util.Arrays;

public final class PlayersByX {
    private final double[] xs, zs;
    /** x 순 자리 → 넣은 번호. */
    private final int[] index;

    /** index[0..n) 의 번호마다 자리 x[번호]·z[번호]. x 가 NaN 이면 누구에게도 가깝지 않으므로 뺀다. */
    public PlayersByX(int[] index, int n, double[] x, double[] z) {
        this.index = Arrays.stream(index, 0, n).filter(i -> !Double.isNaN(x[i])).boxed()
                .sorted(java.util.Comparator.comparingDouble(i -> x[i])).mapToInt(Integer::intValue).toArray();
        xs = new double[this.index.length];
        zs = new double[xs.length];
        for (int k = 0; k < xs.length; k++) {
            xs[k] = x[this.index[k]];
            zs[k] = z[this.index[k]];
        }
    }

    public int index(int k) { return index[k]; }

    /** x 가 mx − r 보다 큰 첫 자리. */
    public int from(double mx, double r) {
        int lo = 0, hi = xs.length;
        while (lo < hi) {
            int mid = lo + hi >>> 1;
            if (xs[mid] > mx - r) hi = mid;
            else lo = mid + 1;
        }
        return lo;
    }

    /** {@link #from} 에서 시작해 이 자리까지는 x 가 mx + r 보다 작다. */
    public boolean until(int k, double mx, double r) { return k < xs.length && xs[k] < mx + r; }

    /** 가로 거리(바닐라 식 dx² + dz²)가 r 보다 가까운가. */
    public boolean within(int k, double mx, double mz, double r) {
        double dx = xs[k] - mx, dz = zs[k] - mz;
        return dx * dx + dz * dz < r * r;
    }

    public int chunkX(int k) { return (int) Math.floor(xs[k]) >> 4; }

    public int chunkZ(int k) { return (int) Math.floor(zs[k]) >> 4; }
}
