// 바닐라 WitherSkullBlock: 위더 해골. 영혼 모래·흙 T자 위에 세 개가 모이면 위더(엔티티).
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.BlockPatternFind;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort("net.minecraft.world.level.block.WitherSkullBlock")
public class WitherSkullBlock extends SkullBlock {

    public WitherSkullBlock(int block) { super(block); }

    @Override
    public void setPlacedBy(BlockLevel level, Pos pos, int state, BlockActor placer, ItemStack stack) { checkSpawn(level, pos); }

    private static final String[] WITHER = {"^^^", "###", "~#~"};

    private static boolean isSkull(int s) { return B.is(s, "minecraft:wither_skeleton_skull") || B.is(s, "minecraft:wither_skeleton_wall_skull"); }

    /**
     * checkSpawn: 평화로움이 아니고, 방금 놓은 것이 위더 해골이며, 틀(해골 셋, #wither_summon_base_blocks T자, 아래 양옆 공기)이
     * 근처에서 어느 방향으로든 맞으면 위더를 넣고(막히면 그대로 둔다) 블록을 지운다.
     */
    public static void checkSpawn(BlockLevel level, Pos pos) {
        if (pos.y() < level.minBuildHeight() || level.difficulty() == 0 || !isSkull(level.getBlockState(pos))) return;
        BlockPatternFind.Match match = BlockPatternFind.find(level, pos, WITHER,
                st -> B.isTag(st, "minecraft:wither_summon_base_blocks"), WitherSkullBlock::isSkull);
        if (match == null) return;
        Pos[] cells = match.cells();
        boolean forwardsX = Dir.DX[match.forwards()] != 0;
        if (level.spawnWither(match.cell(1, 2), forwardsX, () -> CarvedPumpkinBlock.clear(level, cells))) CarvedPumpkinBlock.update(level, cells);
    }
}
