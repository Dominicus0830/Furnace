// 바닐라 TreeFeature 의 정적 칸 판정(LevelSimulatedReader.isStateAtPosition): 이식 줄이 레벨(주인 region)과 칸으로 부른다.
package org.domi.furnace.server.block;

import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.level.levelgen.feature.TreeFeature")
public final class TreeRules {
    private TreeRules() {}

    /** TreeFeature.isAirOrLeaves: 공기이거나 #minecraft:leaves. */
    public static boolean isAirOrLeaves(BlockLevel level, Pos pos) {
        int state = level.getBlockState(pos);
        return B.isAir(state) || B.isTag(state, "minecraft:leaves");
    }

    /** TreeFeature.validTreePos: 공기이거나 #minecraft:replaceable_by_trees. */
    public static boolean validTreePos(BlockLevel level, Pos pos) {
        int state = level.getBlockState(pos);
        return B.isAir(state) || B.isTag(state, "minecraft:replaceable_by_trees");
    }
}
