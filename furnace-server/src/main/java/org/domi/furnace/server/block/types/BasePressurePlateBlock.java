// 바닐라 BasePressurePlateBlock: 압력판 바탕. 아래가 받쳐야 산다. 엔티티가 올라서면 켜지고, 비면 다음 틱에 꺼진다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockBehavior;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.BlockSetType;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;

@VanillaPort("net.minecraft.world.level.block.BasePressurePlateBlock")
public abstract class BasePressurePlateBlock extends BlockBehavior {

    protected final BlockSetType type;

    protected BasePressurePlateBlock(int block) {
        super(block);
        this.type = BlockSetType.of(block);
    }

    protected int pressedTime() { return 20; }

    @Override
    public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) {
        return dir == Dir.DOWN && !canSurvive(state, level, pos) ? B.defaultState("air") : super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    @Override
    public boolean canSurvive(int state, BlockLevel level, Pos pos) {
        Pos below = pos.below();
        return B.canSupportRigidBlock(level, below) || B.canSupportCenter(level, below, Dir.UP);
    }

    @Override
    public void tick(int state, BlockLevel level, Pos pos, RandomSource random) {
        int signal = signalForState(state);
        if (signal > 0) checkPressed(null, level, pos, state, signal);
    }

    /** 판 위 감지 상자(Block.box(1, 0, 1, 15, 4, 15)). */
    protected static final double[] TOUCH = {0.0625, 0.0, 0.0625, 0.9375, 0.25, 0.9375};

    /**
     * 판 위 엔티티 수. 판이 꺼져 있는 동안(눌리려는 순간)에만 Paper 처럼 엔티티마다 플레이어는 PHYSICAL 상호작용, 그 밖은 EntityInteractEvent 를 불러 취소된 것을 뺀다.
     * stopAtFirst: 일반 압력판은 첫 한 명에서 멈추고, 무게 압력판은 모두 센다.
     */
    protected int countOnPlate(BlockLevel level, Pos pos, boolean livingOnly, boolean stopAtFirst) {
        int state = level.getBlockState(pos);
        boolean fire = signalForState(state) == 0;
        return level.countTriggeringEntities(pos.x() + TOUCH[0], pos.y() + TOUCH[1], pos.z() + TOUCH[2],
                pos.x() + TOUCH[3], pos.y() + TOUCH[4], pos.z() + TOUCH[5], livingOnly, fire ? pos : null, state, stopAtFirst);
    }

    /** entityInside: 꺼져 있을 때 엔티티가 닿으면 checkPressed. */
    @Override
    public void entityInside(int state, BlockLevel level, Pos pos, org.domi.furnace.server.entity.Entity entity) {
        pressedBy(state, level, pos);
    }

    /** entityInside 의 몸통 — 엔티티와 플레이어가 같이 쓴다. */
    public void pressedBy(int state, BlockLevel level, Pos pos) {
        int signal = signalForState(state);
        if (signal == 0) checkPressed(null, level, pos, state, signal);
    }

    private void checkPressed(BlockActor entity, BlockLevel level, Pos pos, int state, int old) {
        int signal = signalStrength(level, pos);
        if (old != signal) signal = level.gameEvents().blockRedstone(level.dimension(), pos, state, old, signal);   // 플러그인 BlockRedstoneEvent
        boolean was = old > 0, now = signal > 0;
        if (old != signal) {
            level.setBlock(pos, setSignalForState(state, signal), 2);
            updateNeighbours(level, pos);
        }
        if (!now && was) {
            level.playSound(null, pos, type.pressurePlateClickOff(), "blocks", 1.0F, 1.0F);
            level.gameEvent("minecraft:block_deactivate", pos, entity, -1);
        } else if (now && !was) {
            level.playSound(null, pos, type.pressurePlateClickOn(), "blocks", 1.0F, 1.0F);
            level.gameEvent("minecraft:block_activate", pos, entity, -1);
        }
        if (now) level.scheduleTick(pos, block, pressedTime());
    }

    @Override
    public void onRemove(int state, BlockLevel level, Pos pos, int newState, boolean moved) {
        if (!moved && !B.is(newState, block)) {
            if (signalForState(state) > 0) updateNeighbours(level, pos);
            super.onRemove(state, level, pos, newState, moved);
        }
    }

    protected void updateNeighbours(BlockLevel level, Pos pos) {
        level.updateNeighborsAt(pos, block);
        level.updateNeighborsAt(pos.below(), block);
    }

    @Override
    public int getSignal(int state, BlockLevel level, Pos pos, int dir) { return signalForState(state); }

    @Override
    public int getDirectSignal(int state, BlockLevel level, Pos pos, int dir) { return dir == Dir.UP ? signalForState(state) : 0; }

    @Override
    public boolean isSignalSource(int state) { return true; }

    /** getSignalStrength: 판 위 상자 안 엔티티 수에 따른 세기. */
    protected abstract int signalStrength(BlockLevel level, Pos pos);

    protected abstract int signalForState(int state);

    protected abstract int setSignalForState(int state, int signal);
}
