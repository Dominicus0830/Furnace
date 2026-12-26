package org.domi.furnace.compat.paper;

import com.google.common.base.Preconditions;
import org.bukkit.HeightMap;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.bukkit.generator.ChunkGenerator;

/** 생성 중인 청크의 높이: 바닐라 높이 지도의 조건을 위에서부터 훑어 센다. */
public final class ChunkHeights {

    private ChunkHeights() {}

    public static int highest(ChunkGenerator.ChunkData data, HeightMap map, int x, int z) {
        Preconditions.checkArgument(map != null, "HeightMap cannot be null");
        Preconditions.checkArgument(x >= 0 && x <= 15 && z >= 0 && z <= 15,
                "Cannot get height outside of a chunks bounds, must be between 0 and 15, got x: %s, z: %s", x, z);
        for (int y = data.getMaxHeight() - 1; y >= data.getMinHeight(); y--) {
            if (matches(map, ((CraftBlockData) data.getBlockData(x, y, z)).getState())) return y;
        }
        return data.getMinHeight() - 1;
    }

    private static boolean matches(HeightMap map, net.minecraft.world.level.block.state.BlockState state) {
        return switch (map) {
            case WORLD_SURFACE, WORLD_SURFACE_WG -> !state.isAir();
            case OCEAN_FLOOR, OCEAN_FLOOR_WG -> state.blocksMotion();
            case MOTION_BLOCKING -> state.blocksMotion() || !state.getFluidState().isEmpty();
            case MOTION_BLOCKING_NO_LEAVES -> (state.blocksMotion() || !state.getFluidState().isEmpty())
                    && !(state.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock);
        };
    }
}
