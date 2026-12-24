package org.domi.furnace.server.world.gen.feature;

import org.domi.furnace.server.world.StateIds;
import org.domi.furnace.server.world.BlockAttrs;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.feature.KelpFeature")
public final class KelpFeature implements ConfiguredFeature {

    private static final int WATER_MIN_STATE = StateIds.WATER_FIRST;
    private static final int WATER_MAX_STATE = StateIds.WATER_LAST;

    private final int kelpPlantStateId;
    private final int[] kelpTopStateIds;
    private final int magmaBlockStateId;

    public KelpFeature(int kelpPlantStateId, int[] kelpTopStateIds, int magmaBlockStateId) {
        this.kelpPlantStateId = kelpPlantStateId;
        this.kelpTopStateIds = kelpTopStateIds.clone();
        this.magmaBlockStateId = magmaBlockStateId;
    }

    @Override
    public boolean place(FeatureWorldView view, WorldgenRandom random, int x, int y, int z) {
        int placeY = view.getOceanFloorY(x, z) + 1;
        if (placeY < view.minY() || placeY >= (view.maxY() + 1)) {
            return false;
        }
        if (!isWater(view.getBlock(x, placeY, z))) return false;

        int placed = 0;
        int height = random.nextInt(10) + 1;
        int currentY = placeY;
        for (int offset = 0; offset <= height; offset++) {
            if (currentY < view.minY() || currentY >= (view.maxY() + 1)) break;
            int current = view.getBlock(x, currentY, z);
            int above = (currentY + 1 < (view.maxY() + 1))
                ? view.getBlock(x, currentY + 1, z)
                : 0;
            if (isWater(current) && isWater(above) && canSurviveOn(view.getBlock(x, currentY - 1, z))) {
                if (offset == height) {
                    view.setBlock(x, currentY, z, kelpTopState(random));
                    placed++;
                } else {
                    view.setBlock(x, currentY, z, kelpPlantStateId);
                }
            } else if (offset > 0) {
                int belowY = currentY - 1;
                int under = view.getBlock(x, belowY - 1, z);
                if (canSurviveOn(under) && !isKelp(under)) {
                    view.setBlock(x, belowY, z, kelpTopState(random));
                    placed++;
                }
                break;
            }
            currentY++;
        }

        return placed > 0;
    }

    /** GrowingPlantBlock.canSurvive(자라는 방향 UP) + KelpBlock.canAttachTo: 마그마가 아니고, 켈프이거나 윗면이 단단한 블록 위. */
    private boolean canSurviveOn(int below) {
        if (below == magmaBlockStateId) return false;
        return isKelp(below) || below == kelpPlantStateId || BlockAttrs.get().isFaceSturdy(below, BlockAttrs.UP);
    }

    private static boolean isKelp(int stateId) {
        return stateId >= StateIds.KELP_FIRST && stateId <= StateIds.KELP_LAST;
    }

    private int kelpTopState(WorldgenRandom random) {
        return kelpTopStateIds[random.nextInt(kelpTopStateIds.length)];
    }

    private static boolean isWater(int stateId) {
        return stateId >= WATER_MIN_STATE && stateId <= WATER_MAX_STATE;
    }
}
