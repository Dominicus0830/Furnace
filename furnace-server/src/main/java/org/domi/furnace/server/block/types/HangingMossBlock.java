// 바닐라 HangingMossBlock(1.21.3): 창백한 참나무 잎·원목 아래로 늘어지는 이끼.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockBehavior;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.RandomSource;

@VanillaPort("net.minecraft.world.level.block.HangingMossBlock")
public class HangingMossBlock extends BlockBehavior implements BonemealableBlock {

    private static final Prop TIP = B.prop("tip");

    public HangingMossBlock(int block) { super(block); }

    private boolean canStayAtPosition(BlockLevel level, Pos pos) {
        Pos above = pos.above();
        int state = level.getBlockState(above);
        return MultifaceBlock.canAttachTo(level, Dir.UP, above, state) || isThis(state);
    }

    @Override
    public boolean canSurvive(int state, BlockLevel level, Pos pos) { return canStayAtPosition(level, pos); }

    @Override
    public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) {
        if (!canStayAtPosition(level, pos)) level.scheduleTick(pos, block, 1);
        return TIP.with(state, !isThis(level.getBlockState(pos.below())));
    }

    @Override
    public void tick(int state, BlockLevel level, Pos pos, RandomSource random) {
        if (!canStayAtPosition(level, pos)) level.destroyBlock(pos, true);
    }

    /** getTip: 이어진 이끼의 맨 아래 칸. */
    public Pos getTip(BlockLevel level, Pos pos) {
        Pos p = pos;
        do p = p.below();
        while (isThis(level.getBlockState(p)));
        return p.above();
    }

    @Override
    public boolean isValidBonemealTarget(BlockLevel level, Pos pos, int state) {
        return B.isAir(level.getBlockState(getTip(level, pos).below()));
    }

    @Override
    public boolean isBonemealSuccess(BlockLevel level, RandomSource random, Pos pos, int state) { return true; }

    @Override
    public void performBonemeal(BlockLevel level, RandomSource random, Pos pos, int state) {
        Pos next = getTip(level, pos).below();
        if (B.isAir(level.getBlockState(next))) level.setBlockAndUpdate(next, TIP.with(state, true));
    }
}
