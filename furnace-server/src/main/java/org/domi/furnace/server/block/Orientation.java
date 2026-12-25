// 바닐라 Orientation(1.21.3): 레드스톤 실험 기능(redstone_experiments)에서 이웃 갱신이 들고 다니는 방향 — 위·앞·옆 치우침. 48가지를 미리 만들어 나눠 쓴다.
// 실험 기능이 꺼져 있으면 이웃 갱신의 방향은 늘 null 이다(ExperimentalRedstoneUtils).
package org.domi.furnace.server.block;

import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.level.redstone.Orientation")
public final class Orientation {

    /** 치우침: 옆(side)이 앞 × 위의 왼쪽인가 오른쪽인가. */
    public static final int LEFT = 0, RIGHT = 1;

    private static final Orientation[] ORIENTATIONS = new Orientation[48];

    private final int up, front, sideBias, side, index;
    private final int[] neighbors, horizontal, vertical;

    static {
        for (int up = 0; up < 6; up++) for (int front = 0; front < 6; front++) {
            if (Dir.axis(up) == Dir.axis(front)) continue;
            for (int bias = 0; bias < 2; bias++) {
                Orientation o = new Orientation(up, front, bias);
                ORIENTATIONS[o.index] = o;
            }
        }
    }

    private Orientation(int up, int front, int sideBias) {
        this.up = up;
        this.front = front;
        this.sideBias = sideBias;
        this.index = index(up, front, sideBias);
        int cross = cross(front, up);
        this.side = sideBias == RIGHT ? cross : Dir.opposite(cross);
        this.neighbors = new int[] {Dir.opposite(front), front, side, Dir.opposite(side), Dir.opposite(up), up};
        this.horizontal = new int[] {neighbors[0], neighbors[1], neighbors[2], neighbors[3]};
        this.vertical = new int[] {neighbors[4], neighbors[5]};
    }

    /** 단위 벡터의 외적 a × b 가 가리키는 방향(두 축은 다르다). */
    private static int cross(int a, int b) {
        int x = Dir.DY[a] * Dir.DZ[b] - Dir.DZ[a] * Dir.DY[b], y = Dir.DZ[a] * Dir.DX[b] - Dir.DX[a] * Dir.DZ[b];
        if (x != 0) return x > 0 ? Dir.EAST : Dir.WEST;
        if (y != 0) return y > 0 ? Dir.UP : Dir.DOWN;
        return Dir.DX[a] * Dir.DY[b] - Dir.DY[a] * Dir.DX[b] > 0 ? Dir.SOUTH : Dir.NORTH;
    }

    /** 바닐라 generateIndex — 통신에 실리는 번호. */
    private static int index(int up, int front, int sideBias) {
        int upAxis = Dir.axis(up), frontAxis = Dir.axis(front);
        if (upAxis == frontAxis) throw new IllegalStateException("Up-vector and front-vector can not be on the same axis");
        int first = upAxis == Dir.AXIS_Y ? (frontAxis == Dir.AXIS_X ? 1 : 0) : (frontAxis == Dir.AXIS_Y ? 1 : 0);
        int j = first << 1 | (Dir.positive(front) ? 0 : 1);   // AxisDirection: POSITIVE 0, NEGATIVE 1
        return ((up << 2) + j << 1) + sideBias;
    }

    public static Orientation of(int up, int front, int sideBias) { return ORIENTATIONS[index(up, front, sideBias)]; }

    public static Orientation fromIndex(int index) { return ORIENTATIONS[index]; }

    public static Orientation random(RandomSource random) { return ORIENTATIONS[random.nextInt(ORIENTATIONS.length)]; }

    /** 위를 바꾼다. 앞과 같은 축이면 앞이 옛 위(또는 그 반대)로 넘어간다. */
    public Orientation withUp(int dir) {
        int f = dir == front ? Dir.opposite(up) : dir == Dir.opposite(front) ? up : front;
        return of(dir, f, sideBias);
    }

    /** 앞을 바꾼다. 위와 같은 축이면 위가 옛 앞(또는 그 반대)으로 넘어간다. */
    public Orientation withFront(int dir) {
        int u = dir == up ? Dir.opposite(front) : dir == Dir.opposite(up) ? front : up;
        return of(u, dir, sideBias);
    }

    public Orientation withFrontPreserveUp(int dir) { return Dir.axis(dir) == Dir.axis(up) ? this : withFront(dir); }

    public Orientation withFrontAdjustSideBias(int dir) {
        Orientation o = withFront(dir);
        return front == o.side ? o.withMirror() : o;
    }

    public Orientation withSideBias(int bias) { return of(up, front, bias); }

    public Orientation withMirror() { return withSideBias(sideBias ^ 1); }

    public int front() { return front; }

    public int up() { return up; }

    public int side() { return side; }

    public int sideBias() { return sideBias; }

    public int index() { return index; }

    /** 갱신 순서: 뒤, 앞, 옆, 옆 반대, 아래, 위(그대로 쓰고 고치지 않는다). */
    public int[] directions() { return neighbors; }

    public int[] horizontalDirections() { return horizontal; }

    public int[] verticalDirections() { return vertical; }

    @Override
    public String toString() {
        return "[up=" + Dir.NAME[up] + ",front=" + Dir.NAME[front] + ",sideBias=" + (sideBias == LEFT ? "left" : "right") + "]";
    }
}
