package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.block.entity.TestInstanceBlockEntity;

/** 시험 인스턴스 블록: 편집 화면은 클라이언트가 블록 엔티티 데이터로 연다. */
@VanillaPort("net.minecraft.world.level.block.TestInstanceBlock")
public class TestInstanceBlock extends BaseEntityBlock {

    public TestInstanceBlock(int block) { super(block); }

    @Override
    public BlockEntity newBlockEntity(Pos pos, int state) { return new TestInstanceBlockEntity(pos, state); }

    @Override
    public InteractionResult useWithoutItem(int state, BlockLevel level, Pos pos, BlockActor player, Hit hit) {
        return level.getBlockEntity(pos) instanceof TestInstanceBlockEntity && player.canUseGameMasterBlocks() ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }
}
