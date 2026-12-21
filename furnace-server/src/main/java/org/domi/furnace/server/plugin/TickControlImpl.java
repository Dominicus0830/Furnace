// TickControl 구현 — /tick 명령(TickCommand)과 같은 상태(TickState)를 같은 순서로 바꾼다. 메시지는 보내지 않는다(명령 소스가 없다).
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
        core.broadcastTickState();
    }

    @Override public boolean frozen() { return ts().frozen(); }

    @Override
    public void setFrozen(boolean frozen) {
        if (frozen && ts().sprinting()) core.finishSprint();   // 바닐라: 정지 전에 sprint 를 멈춘다
        ts().setFrozen(frozen);
        core.broadcastTickState();
        core.broadcastTickStep(0);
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
        core.broadcastTickStep(ticks);
        return true;
    }

    @Override
    public boolean stopStepping() {
        if (!ts().cancelSteps()) return false;
        core.broadcastTickStep(0);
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
