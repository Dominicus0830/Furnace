// 상자가 닿는 16칸 구역마다 "찾는 블록이 있을 수도 있는가" — 넓은 칸 찾기가 없는 구역을 칸마다 읽지 않게 한다.
package org.domi.furnace.server.block;

/** {@link ChunkLevel#sectionsMaybeHaving} 의 답. 만든 뒤 블록이 바뀌기 전(한 번의 찾기 안)에만 쓴다. */
public final class SectionMask {
    private final int sx0, sy0, sz0, ny, nz;
    private final boolean[] maybe;

    SectionMask(int sx0, int sy0, int sz0, int ny, int nz, boolean[] maybe) {
        this.sx0 = sx0;
        this.sy0 = sy0;
        this.sz0 = sz0;
        this.ny = ny;
        this.nz = nz;
        this.maybe = maybe;
    }

    /** 이 칸(상자 안)의 구역에 있을 수도 있는가. 거짓이면 이 칸은 확실히 아니다. */
    public boolean at(int x, int y, int z) { return maybe[(((x >> 4) - sx0) * nz + (z >> 4) - sz0) * ny + (y >> 4) - sy0]; }
}
