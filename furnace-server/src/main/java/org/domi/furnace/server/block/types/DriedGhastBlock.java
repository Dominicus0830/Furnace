// 바닐라 1.21.8 DriedGhastBlock: 말린 가스트(hydration 0..3). 물에 잠기면 5000틱마다 불어나고 다 불면 아기 행복한 가스트가 된다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockBehavior;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.PlaceContext;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort("net.minecraft.world.level.block.DriedGhastBlock")
public class DriedGhastBlock extends BlockBehavior {

    static final Prop HYDRATION = B.prop("hydration"), FACING = B.prop("facing");
    public static final int MAX_HYDRATION_LEVEL = 3;
    public static final int HYDRATION_TICK_DELAY = 5000;

    public DriedGhastBlock(int block) { super(block); }

    @Override
    public int getStateForPlacement(PlaceContext ctx) {
        boolean water = Fluids.isWaterSource(ctx.level().getFluidState(ctx.clickedPos()));
        int s = WATERLOGGED.with(defaultState(), water);
        return FACING.with(s, Dir.NAME[Dir.opposite(ctx.horizontalDirection())]);
    }

    @Override
    public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) {
        B.tickWaterlogged(state, level, pos);
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    @Override
    public void tick(int state, BlockLevel level, Pos pos, RandomSource random) {
        int hydration = HYDRATION.intValue(state);
        if (!WATERLOGGED.is(state)) {
            if (hydration > 0) {
                level.setBlock(pos, HYDRATION.withInt(state, hydration - 1), 2);
                level.gameEvent("minecraft:block_change", pos, null, state);
            }
        } else if (hydration < MAX_HYDRATION_LEVEL) {
            level.playSound(null, pos, "minecraft:block.dried_ghast.transition", "blocks", 1.0F, 1.0F);
            level.setBlock(pos, HYDRATION.withInt(state, hydration + 1), 2);
            level.gameEvent("minecraft:block_change", pos, null, state);
        } else {
            level.removeBlock(pos, false);
            int facing = Dir.byName(FACING.valueName(state));
            level.spawnGhastling(pos, facing == Dir.SOUTH ? 0.0F : facing == Dir.WEST ? 90.0F : facing == Dir.NORTH ? 180.0F : 270.0F);
        }
    }

    @Override
    public void randomTick(int state, BlockLevel level, Pos pos, RandomSource random) {
        if ((WATERLOGGED.is(state) || HYDRATION.intValue(state) > 0) && !level.hasScheduledTick(pos, block)) level.scheduleTick(pos, block, HYDRATION_TICK_DELAY);
    }

    @Override
    public boolean placeLiquid(BlockLevel level, Pos pos, int state, int fluidState) {
        if (!super.placeLiquid(level, pos, state, fluidState)) return false;
        level.playSound(null, pos, "minecraft:block.dried_ghast.place_in_water", "blocks", 1.0F, 1.0F);
        return true;
    }

    @Override
    public void setPlacedBy(BlockLevel level, Pos pos, int state, BlockActor placer, ItemStack stack) {
        level.playSound(null, pos, WATERLOGGED.is(state) ? "minecraft:block.dried_ghast.place_in_water" : "minecraft:block.dried_ghast.place", "blocks", 1.0F, 1.0F);
    }
}
