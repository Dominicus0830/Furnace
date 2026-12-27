package net.minecraft.world.level.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.domi.furnace.compat.nms.NmsPaperBody;
import org.domi.furnace.compat.nms.NmsRedstoneWire;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.nms.port.Peers;
import org.domi.furnace.compat.nms.port.gen.BlockPorts;

/** 레드스톤 가루 shim 조각. 가루의 동작은 서버 블록에 이어져 있고, 여기에는 Paper 가 더한 세기 계산만 둔다. */
class RedStoneWireBlock {

    private static final Direction[] FURNACE_SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    // 신호를 묻는 셋은 가루끼리의 신호를 꺼 둔 동안(shouldSignal) 0 이다 — RedstoneWireTurbo 와 플러그인 레벨의 계산이 그 깃발을 쓴다.

    public int getSignal(BlockState state, BlockGetter world, BlockPos pos, Direction direction) {
        if (Peers.otherLevel(world)) return furnacePaperGetSignal(state, world, pos, direction);
        return furnaceSignals() ? BlockPorts.RedStoneWireBlock$getSignal(this, state, world, pos, direction) : 0;
    }

    public int getDirectSignal(BlockState state, BlockGetter world, BlockPos pos, Direction direction) {
        if (Peers.otherLevel(world)) return furnacePaperGetDirectSignal(state, world, pos, direction);
        return furnaceSignals() ? BlockPorts.RedStoneWireBlock$getDirectSignal(this, state, world, pos, direction) : 0;
    }

    public boolean isSignalSource(BlockState state) { return furnaceSignals() && BlockPorts.RedStoneWireBlock$isSignalSource(this, state); }

    private boolean furnaceSignals() { return NmsRedstoneWire.shouldSignal((RedStoneWireBlock) (Object) this); }

    @NmsPaperBody("getSignal")
    private int furnacePaperGetSignal(BlockState state, BlockGetter world, BlockPos pos, Direction direction) {
        throw new UnsupportedNmsCall("RedStoneWireBlock#getSignal", "the generated shells are not on the class path");
    }

    @NmsPaperBody("getDirectSignal")
    private int furnacePaperGetDirectSignal(BlockState state, BlockGetter world, BlockPos pos, Direction direction) {
        throw new UnsupportedNmsCall("RedStoneWireBlock#getDirectSignal", "the generated shells are not on the class path");
    }

    /**
     * Paper: pos1 의 가루 세기를 다시 셈해(pos2 쪽 가루는 뺀다) 달라졌으면 이벤트를 부르고 그 칸에 놓는다. Paper 는 이웃 신호를 읽는 동안 블록 객체의
     * 깃발로 가루끼리의 신호를 끄지만, 그 깃발은 여러 스레드가 나눠 쓰므로 여기서는 가루를 빼고 읽는다(결과는 같다).
     */
    public BlockState calculateCurrentChanges(Level world, BlockPos pos1, BlockPos pos2, BlockState state) {
        boolean vanilla = world.paperConfig().misc.redstoneImplementation == io.papermc.paper.configuration.WorldConfiguration.Misc.RedstoneImplementation.VANILLA;
        BlockState before = state;
        int old = state.getValue(BlockStateProperties.POWER);
        int power = furnaceWire(0, world.getBlockState(pos2));
        int signal = org.domi.furnace.compat.nms.NmsChunks.bridge().signalWithoutWiresNow(world.getWorld().furnaceHandle(), pos1.getX(), pos1.getY(), pos1.getZ());
        if (vanilla && signal > 0 && signal > power - 1) power = signal;
        int wire = 0;
        if (vanilla || signal < 15) {
            for (Direction direction : FURNACE_SIDES) {
                BlockPos side = pos1.relative(direction);
                boolean other = side.getX() != pos2.getX() || side.getZ() != pos2.getZ();
                if (other) wire = furnaceWire(wire, world.getBlockState(side));
                boolean solid = world.getBlockState(side).isRedstoneConductor(world, side);
                if (solid && !world.getBlockState(pos1.above()).isRedstoneConductor(world, pos1.above())) {
                    if (other && pos1.getY() >= pos2.getY()) wire = furnaceWire(wire, world.getBlockState(side.above()));
                } else if (!solid && other && pos1.getY() <= pos2.getY()) {
                    wire = furnaceWire(wire, world.getBlockState(side.below()));
                }
            }
        }
        if (vanilla) {
            power = wire > power ? wire - 1 : Math.max(power - 1, 0);
            if (signal > power - 1) power = signal;
        } else {
            power = Math.max(wire - 1, signal);
        }
        if (old == power) return state;
        var event = new org.bukkit.event.block.BlockRedstoneEvent(world.getWorld().getBlockAt(pos1.getX(), pos1.getY(), pos1.getZ()), old, power);
        org.bukkit.Bukkit.getPluginManager().callEvent(event);
        state = state.setValue(BlockStateProperties.POWER, event.getNewCurrent());
        if (world.getBlockState(pos1) == before && world.setBlock(pos1, state, 18)) NmsRedstoneWire.turbo((RedStoneWireBlock) (Object) this).updateNeighborShapes(world, pos1, state);
        return state;
    }

    private static int furnaceWire(int least, BlockState state) {
        return state.getBlock() instanceof RedStoneWireBlock ? Math.max(least, state.getValue(BlockStateProperties.POWER)) : least;
    }
}
