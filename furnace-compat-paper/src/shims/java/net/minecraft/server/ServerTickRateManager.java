package net.minecraft.server;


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

    @Override public float tickrate() { return org.domi.furnace.compat.CompatInternals.get().tickRate(); }

    @Override public float millisecondsPerTick() { return nanosecondsPerTick() / 1_000_000.0F; }

    /** 바닐라 TickRateManager: {@code (long) (1.0E9F / tickrate)}. */
    @Override public long nanosecondsPerTick() { return (long) (1.0E9F / tickrate()); }

    @Override public boolean isFrozen() { return org.domi.furnace.compat.CompatInternals.get().tickFrozen(); }

    @Override public int frozenTicksToRun() { return org.domi.furnace.compat.CompatInternals.get().tickStepsLeft(); }

    @Override public boolean runsNormally() { return !isFrozen() && !isSteppingForward(); }

    @Override public boolean isSteppingForward() { return frozenTicksToRun() > 0; }

    @Override public void setFrozenTicksToRun(int ticks) {
        if (ticks <= 0) org.domi.furnace.compat.CompatInternals.get().stopStepping();
        else if (isFrozen()) org.domi.furnace.compat.CompatInternals.get().stepTicks(ticks);
    }

    @Override public void setTickRate(float rate) { org.domi.furnace.compat.CompatInternals.get().setTickRate(Math.max(rate, MIN_TICKRATE)); }

    @Override public void setFrozen(boolean frozen) { org.domi.furnace.compat.CompatInternals.get().setTickFrozen(frozen); }

    public boolean isSprinting() { return org.domi.furnace.compat.CompatInternals.get().tickSprinting(); }

    public boolean stepGameIfPaused(int ticks) { return org.domi.furnace.compat.CompatInternals.get().stepTicks(ticks); }

    public boolean stopStepping() { return org.domi.furnace.compat.CompatInternals.get().stopStepping(); }

    public boolean stopSprinting() { return org.domi.furnace.compat.CompatInternals.get().stopTickSprint(); }

    public boolean stopSprinting(boolean sendReport) { return org.domi.furnace.compat.CompatInternals.get().stopTickSprint(); }

    public boolean requestGameToSprint(int ticks) { return org.domi.furnace.compat.CompatInternals.get().requestTickSprint(ticks); }
}
