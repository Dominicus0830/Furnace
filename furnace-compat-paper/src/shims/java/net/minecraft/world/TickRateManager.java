package net.minecraft.world;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** 바닐라 TickRateManager(Mojang 이름 shim): 틱 속도·정지 상태를 쥐는 기본 구현. 서버의 것은 {@code ServerTickRateManager} 가 서버 상태에 건다. */
class TickRateManager {

    public static final float MIN_TICKRATE = 1.0F;

    protected float tickrate = 20.0F;
    protected long nanosecondsPerTick = 50_000_000L;
    protected int frozenTicksToRun;
    protected boolean runGameElements = true;
    protected boolean isFrozen;

    public TickRateManager() {}

    public void setTickRate(float rate) {
        tickrate = Math.max(rate, MIN_TICKRATE);
        nanosecondsPerTick = (long) (1.0E9F / tickrate);
    }

    public float tickrate() { return tickrate; }

    public float millisecondsPerTick() { return nanosecondsPerTick / 1_000_000.0F; }

    public long nanosecondsPerTick() { return nanosecondsPerTick; }

    public boolean runsNormally() { return runGameElements; }

    public boolean isSteppingForward() { return frozenTicksToRun > 0; }

    public void setFrozenTicksToRun(int ticks) { frozenTicksToRun = ticks; }

    public int frozenTicksToRun() { return frozenTicksToRun; }

    public void setFrozen(boolean frozen) { isFrozen = frozen; }

    public boolean isFrozen() { return isFrozen; }

    public void tick() {
        runGameElements = !isFrozen || frozenTicksToRun > 0;
        if (frozenTicksToRun > 0) frozenTicksToRun--;
    }

    public boolean isEntityFrozen(Entity entity) {
        if (runsNormally() || entity instanceof Player) return false;
        for (Entity passenger : entity.getIndirectPassengers()) if (passenger instanceof Player) return false;   // 바닐라 countPlayerPassengers() > 0
        return true;
    }
}
