// TickControl 구현 — 틱 상태(TickState)를 바꾼다(Furnace API 전용. 1.20.1 에는 /tick 명령이 없다).
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.world.TickControl;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.world.TickState;
import org.domi.furnace.server.world.World;

final class TickControlImpl implements TickControl {

    private final ServerCore core;

    TickControlImpl(ServerCore core) { this.core = core; }

    private TickState ts() { return core.tickState(); }

    @Override public float rate() { return ts().rate(); }

    @Override
    public void setRate(float rate) {
        if (!(rate >= 1.0F)) throw new IllegalArgumentException("tick rate must be at least 1.0: " + rate);
        TickState ts = ts();
        ts.setRate(rate);
        for (World w : core.worlds()) w.setTickNanos(ts.nanosPerTick());
    }

    @Override public boolean frozen() { return ts().frozen(); }

    @Override
    public void setFrozen(boolean frozen) {
        if (frozen && ts().sprinting()) core.finishSprint();   // 바닐라: 정지 전에 sprint 를 멈춘다
        ts().setFrozen(frozen);
    }

    @Override public boolean stepping() { return ts().globalStepsLeft() > 0; }

    @Override public boolean sprinting() { return ts().sprinting(); }

    @Override public int remainingSteps() { return ts().globalStepsLeft(); }

    @Override public int remainingSprintTicks() { return ts().sprinting() ? (int) Math.min(Integer.MAX_VALUE, ts().sprintGlobalLeft()) : 0; }

    @Override
    public boolean step(int ticks) {
        if (ticks < 1) throw new IllegalArgumentException("ticks must be positive: " + ticks);
        TickState ts = ts();
        if (!ts.frozen()) return false;
        ts.startStep(ticks);
        return true;
    }

    @Override
    public boolean stopStepping() {
        if (!ts().cancelSteps()) return false;
        return true;
    }

    @Override
    public boolean sprint(int ticks) {
        if (ticks < 1) throw new IllegalArgumentException("ticks must be positive: " + ticks);
        return core.startSprint(ticks);
    }

    @Override public boolean stopSprinting() { return core.finishSprint(); }

    @Override public long averageTickNanos() { return ts().averageTickNanos(); }

    @Override public long[] tickTimesNanos() { return ts().sampleCopy(); }

    @Override public long[] tickTimesNanos(int window) { return ts().sampleCopy(window); }
}
