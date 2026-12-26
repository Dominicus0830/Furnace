// 바닐라 Heightmap.primeHeightmaps 의 특이점을 가려내는 시험 도구.
// 바닐라는 네 하이트맵의 목록과 반복자를 256열이 함께 쓴다. 앞 열에서 자리를 못 찾은 하이트맵(예: 위에서 아래까지 막는 블록이 없는 열)은
// 목록에 남고, 다음 열에서 반복자를 처음 종류 수만큼만 되감아 앞쪽 하이트맵을 건너뛴다. 그 열은 진짜 높이보다 낮게 적힌다.
// 판과 관계없이 있는 버그라 Furnace 는 진짜 높이를 쓴다. 정답표와 견줄 때 이 모형이 짚은 칸만 빼고 본다.
package org.domi.furnace.server.world;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.Blocks;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.Fluids;

final class VanillaPrimeSkew {

    private VanillaPrimeSkew() {}

    /** [하이트맵 종류][z * 16 + x]: 바닐라 반복문이 진짜 높이와 다른 값을 적는 칸. cells 는 (y * 16 + z) * 16 + x. */
    static boolean[][] of(int[] cells) { return of(cells, 0, 1, 2, 3); }

    /** 이 종류들만 한꺼번에 만들 때. */
    static boolean[][] of(int[] cells, int... types) {
        int[][] vanilla = new int[4][256], real = new int[4][256];
        int top = cells.length / 256 - 1;
        List<Integer> list = new ArrayList<>();
        int cursor = 0;
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            int i = z * 16 + x;
            for (int t : types) list.add(t);
            for (int y = top; y >= 0; y--) {
                int s = cells[y * 256 + i];
                if (s == 0) continue;
                for (int t : types) if (real[t][i] == 0 && opaque(t, s)) real[t][i] = y + 1;
            }
            for (int y = top; y >= 0; y--) {
                int s = cells[y * 256 + i];
                if (s == 0) continue;
                while (cursor < list.size()) {
                    int t = list.get(cursor);
                    if (opaque(t, s)) {
                        vanilla[t][i] = y + 1;
                        list.remove(cursor);
                    } else {
                        cursor++;
                    }
                }
                if (list.isEmpty()) break;
                cursor = Math.max(0, cursor - types.length);
            }
        }
        boolean[][] out = new boolean[4][256];
        for (int t = 0; t < 4; t++) for (int i = 0; i < 256; i++) out[t][i] = vanilla[t][i] != real[t][i];
        return out;
    }

    /** 그 하이트맵이 세는 상태인가: WORLD_SURFACE, OCEAN_FLOOR, MOTION_BLOCKING, MOTION_BLOCKING_NO_LEAVES 순. */
    private static boolean opaque(int type, int state) {
        if (type == 0) return !ChunkSection.isAir(state);
        boolean motion = BlockAttrs.get().blocksMotion(state);
        if (type == 1) return motion;
        if (!motion && Fluids.isEmpty(BlockBehaviors.of(state).getFluidState(state))) return false;
        return type == 2 || !(BlockBehaviors.of(state) instanceof org.domi.furnace.server.block.types.LeavesBlock);
    }
}
