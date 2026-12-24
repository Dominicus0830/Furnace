// 생성 중 밝기 판정 — 빛 엔진을 돌리지 않고 좁은 둘레만 본다. 후처리(바닐라 LevelChunk.postProcessGeneration)는 청크가 빛까지 다 만들어진 뒤라
// 버섯(MushroomBlock.canSurvive 의 밝기 13 미만)이 그때 다시 걸러진다.
package org.domi.furnace.server.world.gen.feature;

import org.domi.furnace.server.light.LightTables;
import org.domi.furnace.server.world.block.BlockShapes;

public final class WorldgenLight {

    private WorldgenLight() {}

    /** 블록 빛이 min 이상인가. 가장 센 광원이 15 라 15 - min 칸 안의 광원만 거슬러 찾는다. */
    public static boolean blockLightAtLeast(FeatureWorldView view, int x, int y, int z, int min) {
        return reaches(view, x, y, z, view.getBlock(x, y, z), min);
    }

    private static boolean reaches(FeatureWorldView view, int x, int y, int z, int state, int need) {
        if (LightTables.lightEmission(state) >= need) return true;
        int left = need + Math.max(1, LightTables.lightBlock(state));   // 이 칸에 들어오려면 이웃 빛이 이만큼은 돼야 한다
        if (left > 15) return false;
        for (int d = 0; d < 6; d++) {
            int nx = x + BlockShapes.DX[d], ny = y + BlockShapes.DY[d], nz = z + BlockShapes.DZ[d];
            int from = view.getBlock(nx, ny, nz);
            if (LightTables.lightBlockInto(from, state, BlockShapes.opposite(d), 0) != 0) continue;
            if (reaches(view, nx, ny, nz, from, left)) return true;
        }
        return false;
    }
}
