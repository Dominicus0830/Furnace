// 바닐라 ExperimentalRedstoneWireEvaluator(1.21.3, redstone_experiments): 이어진 가루를 한 번에 다 계산한 뒤 고쳐 놓고, 방향(Orientation) 순서로 이웃에 알린다.
// 먼저 꺼지는 쪽을 0 으로 내리고, 그다음 다시 켜지는 쪽을 올린다. 갱신 한 번마다 새로 만든다.
package org.domi.furnace.server.block.types;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockInfo;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.NeighborUpdater;
import org.domi.furnace.server.block.Orientation;
import org.domi.furnace.server.block.Pos;

@VanillaPort("net.minecraft.world.level.redstone.ExperimentalRedstoneWireEvaluator")
final class ExperimentalRedstoneWireEvaluator {

    private final RedStoneWireBlock wire;
    private final Deque<Pos> wiresToTurnOff = new ArrayDeque<>();
    private final Deque<Pos> wiresToTurnOn = new ArrayDeque<>();
    /** 칸 → (방향 번호 << 4 | 세기). 넣은 순서대로 돈다. */
    private final Map<Pos, Integer> updatedWires = new LinkedHashMap<>();

    ExperimentalRedstoneWireEvaluator(RedStoneWireBlock wire) { this.wire = wire; }

    void updatePowerStrength(BlockLevel level, Pos pos, int state, Orientation from, boolean added) {
        Orientation orientation = (from != null ? from : Orientation.random(level.random())).withUp(Dir.UP).withSideBias(Orientation.LEFT);
        calculateCurrentChanges(level, pos, orientation);
        Iterator<Map.Entry<Pos, Integer>> it = updatedWires.entrySet().iterator();
        for (boolean first = true; it.hasNext(); first = false) {
            var entry = it.next();
            Pos p = entry.getKey();
            int power = entry.getValue() & 15;
            int s = level.getBlockState(p);
            boolean isWire = B.is(s, wire.block());
            if (isWire) {
                int old = RedStoneWireBlock.POWER.intValue(s);
                if (old != power) power = level.gameEvents().blockRedstone(level.dimension(), p, s, old, power);   // Paper BlockRedstoneEvent
            }
            if (isWire && RedStoneWireBlock.POWER.intValue(s) != power) {
                int flags = 2;
                if (!added || !first) flags |= NeighborUpdater.SKIP_SHAPE_UPDATE_ON_WIRE;
                level.setBlock(p, RedStoneWireBlock.POWER.withInt(s, power), flags);
            } else {
                it.remove();
            }
        }
        causeNeighborUpdates(level);
        debugOrientations(level);
    }

    private void calculateCurrentChanges(BlockLevel level, Pos pos, Orientation orientation) {
        int state = level.getBlockState(pos);
        if (B.is(state, wire.block())) {
            setPower(pos, RedStoneWireBlock.POWER.intValue(state), orientation);
            wiresToTurnOff.add(pos);
        } else {
            propagateChangeToNeighbors(level, pos, 0, orientation, true);
        }
        while (!wiresToTurnOff.isEmpty()) {
            Pos p = wiresToTurnOff.removeFirst();
            int packed = updatedWires.get(p);
            Orientation o = Orientation.fromIndex(packed >> 4);
            int power = packed & 15;
            int block = wire.getBlockSignal(level, p);
            int incoming = getIncomingWireSignal(level, p);
            int strongest = Math.max(block, incoming);
            int next;
            if (strongest < power) {
                if (block > 0 && !wiresToTurnOn.contains(p)) wiresToTurnOn.add(p);
                next = 0;
            } else {
                next = strongest;
            }
            if (next != power) setPower(p, next, o);
            propagateChangeToNeighbors(level, p, next, o, power > strongest);
        }
        while (!wiresToTurnOn.isEmpty()) {
            Pos p = wiresToTurnOn.removeFirst();
            int packed = updatedWires.get(p);
            int power = packed & 15;
            int block = wire.getBlockSignal(level, p);
            int incoming = getIncomingWireSignal(level, p);
            int strongest = Math.max(block, incoming);
            Orientation o = Orientation.fromIndex(packed >> 4);
            if (strongest > power) setPower(p, strongest, o);
            else if (strongest < power) throw new IllegalStateException("Turning off wire while trying to turn it on. Should not happen.");
            propagateChangeToNeighbors(level, p, strongest, o, false);
        }
    }

    /** 바닐라 updatePowerStrength 끝: redstone_wire_orientations 구독자에게 고친 가루들의 방향. */
    private void debugOrientations(BlockLevel level) {
        var kind = org.domi.furnace.server.debug.DebugKind.REDSTONE_WIRE_ORIENTATIONS;
        if (!level.debugWants(kind)) return;
        updatedWires.forEach((p, packed) -> level.debugBlockValue(p, kind, new org.domi.furnace.server.debug.DebugValues.Wire(packed >> 4)));
    }

    /** 이미 적힌 칸은 처음 방향을 지키고 세기만 바꾼다. */
    private void setPower(Pos pos, int power, Orientation orientation) {
        updatedWires.compute(pos, (p, old) -> (old == null ? orientation.index() : old >> 4) << 4 | power);
    }

    private void propagateChangeToNeighbors(BlockLevel level, Pos pos, int power, Orientation orientation, boolean turningOff) {
        for (int d : orientation.horizontalDirections()) enqueueNeighborWire(level, pos.relative(d), power, orientation.withFront(d), turningOff);
        BlockInfo info = BlockInfo.get();
        for (int v : orientation.verticalDirections()) {
            Pos beyond = pos.relative(v);
            boolean conductor = info.redstoneConductor(level.getBlockState(beyond));
            for (int d : orientation.horizontalDirections()) {
                Pos side = pos.relative(d);
                if (v == Dir.UP && !conductor || v == Dir.DOWN && !info.redstoneConductor(level.getBlockState(side))) {
                    enqueueNeighborWire(level, beyond.relative(d), power, orientation.withFront(d), turningOff);
                }
            }
        }
    }

    private void enqueueNeighborWire(BlockLevel level, Pos pos, int power, Orientation orientation, boolean turningOff) {
        int state = level.getBlockState(pos);
        if (!B.is(state, wire.block())) return;
        int current = getWireSignal(pos, state);
        if (current < power - 1 && !wiresToTurnOn.contains(pos)) {
            wiresToTurnOn.add(pos);
            setPower(pos, current, orientation);
        }
        if (turningOff && current > power && !wiresToTurnOff.contains(pos)) {
            wiresToTurnOff.add(pos);
            setPower(pos, current, orientation);
        }
    }

    private int getWireSignal(Pos pos, int state) {
        Integer packed = updatedWires.get(pos);
        if (packed != null) return packed & 15;
        return B.is(state, wire.block()) ? RedStoneWireBlock.POWER.intValue(state) : 0;
    }

    private int getIncomingWireSignal(BlockLevel level, Pos pos) {
        BlockInfo info = BlockInfo.get();
        int best = 0;
        for (int d : Dir.HORIZONTAL) {
            Pos side = pos.relative(d);
            int s = level.getBlockState(side);
            best = Math.max(best, getWireSignal(side, s));
            Pos above = pos.above();
            if (info.redstoneConductor(s) && !info.redstoneConductor(level.getBlockState(above))) {
                Pos up = side.above();
                best = Math.max(best, getWireSignal(up, level.getBlockState(up)));
            } else if (!info.redstoneConductor(s)) {
                Pos down = side.below();
                best = Math.max(best, getWireSignal(down, level.getBlockState(down)));
            }
        }
        return Math.max(0, best - 1);
    }

    private void causeNeighborUpdates(BlockLevel level) {
        for (var entry : updatedWires.entrySet()) {
            Pos pos = entry.getKey();
            Orientation orientation = Orientation.fromIndex(entry.getValue() >> 4);
            int state = level.getBlockState(pos);
            for (int d : orientation.directions()) {
                if (!isConnected(state, d)) continue;
                Pos next = pos.relative(d);
                int nextState = level.getBlockState(next);
                Orientation o = orientation.withFrontPreserveUp(d);
                level.neighborChanged(nextState, next, wire.block(), o, false);
                if (!B.behavior(nextState).isRedstoneConductor(nextState, level, next)) continue;
                for (int e : o.directions()) {
                    if (e != Dir.opposite(d)) level.neighborChanged(next.relative(e), wire.block(), o.withFrontPreserveUp(e));
                }
            }
        }
    }

    /** 옆은 이어진 쪽만, 아래는 늘, 위는 아니다. */
    private static boolean isConnected(int state, int dir) {
        if (dir == Dir.UP) return false;
        return dir == Dir.DOWN || RedStoneWireBlock.connected(state, dir);
    }
}
