// 바닐라 CreakingHeartBlock(1.21.3): 창백한 참나무 원목 사이에 있으면 깨어나고, 밤에 크리킹을 불러낸다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.PlaceContext;
import org.domi.furnace.server.block.PlayerActor;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.block.entity.CreakingHeartBlockEntity;

@VanillaPort("net.minecraft.world.level.block.CreakingHeartBlock")
public class CreakingHeartBlock extends BaseEntityBlock {

    public static final Prop AXIS = B.prop("axis");
    public static final Prop CREAKING = B.prop("creaking");
    private static final String LOGS = "minecraft:pale_oak_logs";

    public CreakingHeartBlock(int block) { super(block); }

    @Override
    public BlockEntity newBlockEntity(Pos pos, int state) { return new CreakingHeartBlockEntity(pos, state); }

    /** canSummonCreaking: 자연 차원의 밤. */
    public static boolean canSummonCreaking(BlockLevel level) {
        return level.dimensionType().natural() && level instanceof org.domi.furnace.server.block.ChunkLevel cl && cl.isNight();
    }

    /** hasRequiredLogs: 축 양끝이 같은 축의 창백한 참나무 원목. */
    public static boolean hasRequiredLogs(int state, BlockLevel level, Pos pos) {
        String axis = AXIS.valueName(state);
        for (int dir : Dir.ALL) {
            if (!Dir.axisName(Dir.axis(dir)).equals(axis)) continue;
            int s = level.getBlockState(pos.relative(dir));
            if (!B.isTag(s, LOGS) || !AXIS.valueName(s).equals(axis)) return false;
        }
        return true;
    }

    private static int updateState(int state, BlockLevel level, Pos pos) {
        boolean logs = hasRequiredLogs(state, level, pos);
        return logs && CREAKING.valueName(state).equals("disabled") ? CREAKING.with(state, "dormant") : state;
    }

    @Override
    public int getStateForPlacement(PlaceContext ctx) {
        return updateState(AXIS.with(defaultState(), Dir.axisName(Dir.axis(ctx.clickedFace()))), ctx.level(), ctx.clickedPos());
    }

    @Override
    public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) {
        return updateState(state, level, pos);
    }

    @Override
    public void onRemove(int state, BlockLevel level, Pos pos, int newState, boolean moved) {
        if (level.getBlockEntity(pos) instanceof CreakingHeartBlockEntity be) be.removeProtector(null);
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public int playerWillDestroy(BlockLevel level, Pos pos, int state, BlockActor player) {
        if (level.getBlockEntity(pos) instanceof CreakingHeartBlockEntity be) {
            be.removeProtector(player instanceof PlayerActor pa ? pa.player() : null);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public boolean hasAnalogOutputSignal(int state) { return true; }

    @Override
    public int getAnalogOutputSignal(int state, BlockLevel level, Pos pos) {
        if (!CREAKING.valueName(state).equals("active")) return 0;
        return level.getBlockEntity(pos) instanceof CreakingHeartBlockEntity be ? be.getAnalogOutputSignal() : 0;
    }
}
