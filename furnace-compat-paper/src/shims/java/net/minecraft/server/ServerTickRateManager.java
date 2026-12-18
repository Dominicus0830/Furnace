package net.minecraft.server;

import org.domi.furnace.api.internal.Internals;

/**
 * 서버 틱 속도 관리자(Mojang 이름 shim, 2026-12-17): 바닐라 {@code ServerTickRateManager} 의 공개 면을 Furnace 서버의 틱 상태(/tick 이 바꾸는 것과 같은 상태)에 그대로 건다.
 * 속도·정지·step·sprint 를 읽고 바꾸는 모든 호출이 /tick 명령과 같은 결과(접속자 알림 포함)를 낸다. 부모의 보호 필드(tickrate 등)는 서버 상태를
 * 비추지 못하므로 쓰지 않고 접근자를 모두 덮어쓴다. 서버 안에는 이 관리자가 하나뿐이다({@link MinecraftServer#tickRateManager()}).
 */
class ServerTickRateManager {

    private final MinecraftServer server;

    public ServerTickRateManager(MinecraftServer server) {
        super();
        this.server = server;
    }

    @Override public float tickrate() { return Internals.get().tickRate(); }

    @Override public float millisecondsPerTick() { return nanosecondsPerTick() / 1_000_000.0F; }

    /** 바닐라 TickRateManager: {@code (long) (1.0E9F / tickrate)}. */
    @Override public long nanosecondsPerTick() { return (long) (1.0E9F / tickrate()); }

    @Override public boolean isFrozen() { return Internals.get().tickFrozen(); }

    @Override public int frozenTicksToRun() { return Internals.get().tickStepsLeft(); }

    @Override public boolean runsNormally() { return !isFrozen() && !isSteppingForward(); }

    @Override public boolean isSteppingForward() { return frozenTicksToRun() > 0; }

    @Override public void setFrozenTicksToRun(int ticks) {
        if (ticks <= 0) Internals.get().stopStepping();
        else if (isFrozen()) Internals.get().stepTicks(ticks);
    }

    @Override public void setTickRate(float rate) { Internals.get().setTickRate(Math.max(rate, MIN_TICKRATE)); }

    @Override public void setFrozen(boolean frozen) { Internals.get().setTickFrozen(frozen); }

    public boolean isSprinting() { return Internals.get().tickSprinting(); }

    public boolean stepGameIfPaused(int ticks) { return Internals.get().stepTicks(ticks); }

    public boolean stopStepping() { return Internals.get().stopStepping(); }

    public boolean stopSprinting() { return Internals.get().stopTickSprint(); }

    public boolean stopSprinting(boolean sendReport) { return Internals.get().stopTickSprint(); }

    public boolean requestGameToSprint(int ticks) { return Internals.get().requestTickSprint(ticks); }
}
