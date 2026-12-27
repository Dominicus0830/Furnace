// region 플레이어들의 티켓이 덮는 청크를 비트 격자로 한 번에 그린 것. 안 쓰는 청크 고르기(Region.evictIdleChunks)가 매 틱 모든 청크를
// 물으므로, 청크마다 플레이어를 훑는 대신 비트 하나만 읽는다. 답은 플레이어마다 체비셰프 거리를 잰 것과 같다.
package org.domi.furnace.server.world;

final class TicketCover {

    /** 격자 칸 상한(1M 칸 = 128KB). 한 region 안에서 플레이어가 이보다 멀리 흩어지면(막 먼 곳으로 순간이동한 틱) 격자를 만들지 않는다. */
    private static final long MAX_CELLS = 1 << 20;

    private int[] at = new int[16];
    private int n;
    private long[] bits = new long[0];
    private int minX, minZ, width, height, stride;

    void reset() { n = 0; }

    /** 티켓을 다는 플레이어의 청크와 그 티켓이 덮는 체비셰프 거리(플레이어마다 다를 수 있다). */
    void add(int cx, int cz, int range) {
        if (n + 3 > at.length) at = java.util.Arrays.copyOf(at, at.length * 2);
        at[n++] = cx;
        at[n++] = cz;
        at[n++] = range;
    }

    /** 넣은 플레이어마다 자기 거리 안을 칠한다. 너무 넓으면 false — {@link #covers} 를 쓰면 안 된다. */
    boolean paint() {
        width = height = 0;
        if (n == 0) return true;
        long x0 = Long.MAX_VALUE, x1 = Long.MIN_VALUE, z0 = Long.MAX_VALUE, z1 = Long.MIN_VALUE;
        for (int i = 0; i < n; i += 3) {
            int range = at[i + 2];
            x0 = Math.min(x0, (long) at[i] - range);
            x1 = Math.max(x1, (long) at[i] + range);
            z0 = Math.min(z0, (long) at[i + 1] - range);
            z1 = Math.max(z1, (long) at[i + 1] + range);
        }
        long w = x1 - x0 + 1, h = z1 - z0 + 1;
        if (w > MAX_CELLS || h > MAX_CELLS || (w + 63 >> 6 << 6) * h > MAX_CELLS) return false;
        minX = (int) x0;
        minZ = (int) z0;
        width = (int) w;
        height = (int) h;
        stride = width + 63 >> 6;
        int words = stride * height;
        if (bits.length < words) bits = new long[words];
        else java.util.Arrays.fill(bits, 0, words, 0L);
        for (int i = 0; i < n; i += 3) {
            int range = at[i + 2];
            int from = at[i] - range - minX, to = from + 2 * range;   // 양 끝 포함
            int a = from >> 6, b = to >> 6;
            long head = -1L << from, tail = -1L >>> 63 - (to & 63);
            int row = (at[i + 1] - range - minZ) * stride;
            for (int dz = 0; dz <= 2 * range; dz++, row += stride) {
                if (a == b) {
                    bits[row + a] |= head & tail;
                    continue;
                }
                bits[row + a] |= head;
                for (int k = a + 1; k < b; k++) bits[row + k] = -1L;
                bits[row + b] |= tail;
            }
        }
        return true;
    }

    boolean covers(int cx, int cz) {
        int x = cx - minX, z = cz - minZ;
        return x >= 0 && z >= 0 && x < width && z < height && (bits[z * stride + (x >> 6)] >>> x & 1) != 0;
    }
}
