package org.domi.furnace.compat.nms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.NeighborUpdater;
import org.domi.furnace.api.internal.ChunkInternals;

/**
 * 레벨의 이웃 갱신기({@code Level.neighborUpdater}): 부른 갱신을 서버 갱신기에 그대로 넣는다. 갱신이 도는 중이면 서버와 같은 차례에 서고 플러그인
 * BlockPhysicsEvent 도 거친다. 갱신받는 칸의 주인 스레드면 바로, 다른 스레드면 주인 작업으로 한다({@link NmsEffects}).
 */
public final class NmsNeighborUpdater implements NeighborUpdater {

    private final Level level;

    public NmsNeighborUpdater(Level level) { this.level = level; }

    @Override
    public void shapeUpdate(Direction direction, BlockState neighborState, BlockPos pos, BlockPos neighborPos, int flags, int recursionLeft) {
        NmsEffects.run(level, pos, ChunkInternals.EFFECT_UPDATER_SHAPE, neighborState.furnaceStateId(), flags, Math.addExact(Math.multiplyExact(recursionLeft, 8), direction.ordinal()),
                neighborPos.asLong(), "Level#neighborShapeChanged");
    }

    @Override
    public void neighborChanged(BlockPos pos, Block sourceBlock, BlockPos sourcePos) {
        NmsEffects.run(level, pos, ChunkInternals.EFFECT_UPDATER_NEIGHBOR, sourceBlock.defaultBlockState().furnaceStateId(), 0, 0, sourcePos.asLong(), "Level#neighborChanged");
    }

    @Override
    public void neighborChanged(BlockState state, BlockPos pos, Block sourceBlock, BlockPos sourcePos, boolean moved) {
        NmsEffects.run(level, pos, ChunkInternals.EFFECT_UPDATER_NEIGHBOR_STATE, state.furnaceStateId(), sourceBlock.defaultBlockState().furnaceStateId(), moved ? 1 : 0,
                sourcePos.asLong(), "Level#neighborChanged");
    }

    @Override
    public void updateNeighborsAtExceptFromFacing(BlockPos pos, Block sourceBlock, Direction skip) {
        NmsEffects.run(level, pos, ChunkInternals.EFFECT_UPDATER_NEIGHBORS, sourceBlock.defaultBlockState().furnaceStateId(), skip == null ? -1 : skip.ordinal(), 0, 0L,
                "Level#updateNeighborsAtExceptFromFacing");
    }
}
