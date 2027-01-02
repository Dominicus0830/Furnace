// 바닐라 FlowerBedBlock: 분홍 꽃잎·들꽃(1~4장). 같은 것을 더 놓으면 장 수가 는다. 뼛가루로 늘고, 4장이면 아이템을 떨군다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockItems;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.PlaceContext;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort("net.minecraft.world.level.block.FlowerBedBlock")
public class FlowerBedBlock extends VegetationBlock implements BonemealableBlock {

    private static final Prop FACING = B.prop("facing"), AMOUNT = B.prop("flower_amount");

    public FlowerBedBlock(int block) { super(block); }

    @Override
    public boolean canBeReplaced(int state, PlaceContext ctx) {
        return SegmentableBlock.canBeReplaced(state, ctx, block, AMOUNT) || super.canBeReplaced(state, ctx);
    }

    @Override
    public int getStateForPlacement(PlaceContext ctx) { return SegmentableBlock.getStateForPlacement(ctx, block, defaultState(), AMOUNT, FACING); }

    @Override
    public boolean isValidBonemealTarget(BlockLevel level, Pos pos, int state) { return true; }

    @Override
    public boolean isBonemealSuccess(BlockLevel level, RandomSource random, Pos pos, int state) { return true; }

    @Override
    public void performBonemeal(BlockLevel level, RandomSource random, Pos pos, int state) {
        int n = AMOUNT.intValue(state);
        if (n < 4) level.setBlock(pos, AMOUNT.withInt(state, n + 1), 2);
        else level.popResource(pos, new ItemStack(BlockItems.asItemId(block), 1));
    }
}
