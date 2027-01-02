// 바닐라 LeafLitterBlock: 낙엽(1~4조각). 윗면이 단단한 블록 위에서만 남는다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.PlaceContext;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;

@VanillaPort("net.minecraft.world.level.block.LeafLitterBlock")
public class LeafLitterBlock extends VegetationBlock {

    private static final Prop FACING = B.prop("facing"), AMOUNT = B.prop("segment_amount");

    public LeafLitterBlock(int block) { super(block); }

    @Override
    public boolean canBeReplaced(int state, PlaceContext ctx) {
        return SegmentableBlock.canBeReplaced(state, ctx, block, AMOUNT) || super.canBeReplaced(state, ctx);
    }

    @Override
    public boolean canSurvive(int state, BlockLevel level, Pos pos) {
        Pos below = pos.below();
        return B.isFaceSturdy(level.getBlockState(below), level, below, Dir.UP);
    }

    @Override
    public int getStateForPlacement(PlaceContext ctx) { return SegmentableBlock.getStateForPlacement(ctx, block, defaultState(), AMOUNT, FACING); }
}
