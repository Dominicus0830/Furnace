package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.Orientation;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.block.entity.TestBlockEntity;
import org.domi.furnace.server.gametest.TestBlockMode;
import org.domi.furnace.server.block.RandomSource;

/** 시험 블록: 시작 모드는 신호를 내고, 나머지 모드는 신호를 받으면 걸린다. 편집 화면은 클라이언트가 연다. */
@VanillaPort("net.minecraft.world.level.block.TestBlock")
public class TestBlock extends BaseEntityBlock {

    private static final Prop MODE = B.prop("mode");

    public TestBlock(int block) { super(block); }

    @Override
    public BlockEntity newBlockEntity(Pos pos, int state) { return new TestBlockEntity(pos, state); }

    @Override
    public InteractionResult useWithoutItem(int state, BlockLevel level, Pos pos, BlockActor player, Hit hit) {
        return level.getBlockEntity(pos) instanceof TestBlockEntity && player.canUseGameMasterBlocks() ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    /** getCloneItemStack: 모드를 실은 시험 블록(놓을 때는 block_state 부품이 그대로 상태가 된다). */
    @Override
    public org.domi.furnace.server.entity.ItemStack cloneItem(int state, BlockLevel level, Pos pos, boolean includeData) {
        return org.domi.furnace.server.item.ItemTools.with(super.cloneItem(state, level, pos, includeData), "minecraft:block_state",
                java.util.Map.of("mode", MODE.valueName(state)));
    }

    @Override
    public void tick(int state, BlockLevel level, Pos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof TestBlockEntity be) be.reset(level);
    }

    @Override
    public void neighborChanged(int state, BlockLevel level, Pos pos, int sourceBlock, Orientation orientation, boolean moved) {
        if (!(level.getBlockEntity(pos) instanceof TestBlockEntity be) || be.mode() == TestBlockMode.START) return;
        boolean signal = level.hasNeighborSignal(pos);
        boolean was = be.isPowered();
        if (signal && !was) {
            be.setPowered(true);
            be.trigger(level);
        } else if (!signal && was) {
            be.setPowered(false);
        }
    }

    @Override
    public int getSignal(int state, BlockLevel level, Pos pos, int dir) {
        if (!MODE.valueName(state).equals(TestBlockMode.START.stateName)) return 0;
        return level.getBlockEntity(pos) instanceof TestBlockEntity be && be.isPowered() ? 15 : 0;
    }
}
