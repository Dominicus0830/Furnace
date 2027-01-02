// 바닐라 CopperGolemStatueBlock(밀랍 바른 구리 골렘 조각상): 우클릭으로 자세를 바꾼다. 비교기 신호 = 자세 번호 + 1.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.PlaceContext;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.block.entity.CopperGolemStatueBlockEntity;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.ItemTools;

@VanillaPort("net.minecraft.world.level.block.CopperGolemStatueBlock")
public class CopperGolemStatueBlock extends BaseEntityBlock {

    static final Prop FACING = B.prop("facing"), POSE = B.prop("copper_golem_pose");

    public CopperGolemStatueBlock(int block) { super(block); }

    @Override
    public int getStateForPlacement(PlaceContext ctx) {
        int s = FACING.with(defaultState(), Dir.NAME[Dir.opposite(ctx.horizontalDirection())]);
        return WATERLOGGED.with(s, B.waterAt(ctx));
    }

    @Override
    public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) {
        B.tickWaterlogged(state, level, pos);
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    @Override
    public BlockEntity newBlockEntity(Pos pos, int state) { return new CopperGolemStatueBlockEntity(pos, state); }

    @Override
    public boolean shouldChangedStateKeepBlockEntity(int oldState) { return B.isTag(oldState, "minecraft:copper_golem_statues"); }

    @Override
    public InteractionResult useItemOn(ItemStack stack, int state, BlockLevel level, Pos pos, BlockActor player, int hand, Hit hit) {
        if (!stack.isEmpty() && B.holdsTag(stack, "minecraft:axes")) return InteractionResult.PASS;
        return updatePose(level, state, pos, player);
    }

    protected InteractionResult updatePose(BlockLevel level, int state, Pos pos, BlockActor player) {
        int next = POSE.with(state, (POSE.get(state) + 1) % 4);
        if (!B.entityChange(level, player, pos, next)) return InteractionResult.PASS;   // Paper EntityChangeBlockEvent
        level.playSound(null, pos, "minecraft:entity.copper_golem_become_statue", "blocks", 1.0F, 1.0F);
        level.setBlock(pos, next, 3);
        level.gameEvent("minecraft:block_change", pos, player, next);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hasAnalogOutputSignal(int state) { return true; }

    @Override
    public int getAnalogOutputSignal(int state, BlockLevel level, Pos pos) { return POSE.get(state) + 1; }

    @Override
    public void onRemove(int state, BlockLevel level, Pos pos, int newState, boolean moved) {
        if (!B.is(newState, block)) level.updateNeighbourForOutputSignal(pos, block);
        super.onRemove(state, level, pos, newState, moved);
    }

    /** getCloneItemStack: 이름과 자세를 실은 조각상. */
    @Override
    public ItemStack cloneItem(int state, BlockLevel level, Pos pos, boolean includeData) {
        ItemStack stack = super.cloneItem(state, level, pos, includeData);
        if (!(level.getBlockEntity(pos) instanceof CopperGolemStatueBlockEntity be)) return stack;
        for (var e : be.collectComponents().entrySet()) stack = ItemTools.with(stack, e.getKey(), e.getValue());
        return ItemTools.with(stack, "minecraft:block_state", java.util.Map.of("copper_golem_pose", POSE.valueName(state)));
    }
}
