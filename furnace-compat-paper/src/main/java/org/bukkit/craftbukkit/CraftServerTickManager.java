package org.bukkit.craftbukkit;

import org.bukkit.ServerTickManager;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.world.TickControl;

/** Paper CraftServerTickManager 와 같은 모양 — Furnace TickControl(/tick 상태) 위에 있다. */
public final class CraftServerTickManager implements ServerTickManager {

    static final CraftServerTickManager INSTANCE = new CraftServerTickManager();

    private CraftServerTickManager() { }

    private static TickControl c() { return org.domi.furnace.compat.paper.Compat.furnace().tickControl(); }

    @Override public boolean isRunningNormally() { TickControl c = c(); return !c.frozen() || c.stepping(); }

    @Override public boolean isStepping() { return c().stepping(); }

    @Override public boolean isSprinting() { return c().sprinting(); }

    @Override public boolean isFrozen() { return c().frozen(); }

    @Override public void setFrozen(boolean frozen) { c().setFrozen(frozen); }

    @Override public float getTickRate() { return c().rate(); }

    @Override
    public void setTickRate(float tick) {
        com.google.common.base.Preconditions.checkArgument(tick >= 1.0F, "tick rate must be at least 1.0F");
        c().setRate(tick);
    }

    @Override public boolean requestGameToSprint(int ticks) { return c().sprint(ticks); }

    @Override public boolean stopSprinting() { return c().stopSprinting(); }

    @Override public boolean stepGameIfPaused(int ticks) { return c().step(ticks); }

    @Override public boolean stopStepping() { return c().stopStepping(); }

    @Override public int getRemainingSprintTicks() { return c().remainingSprintTicks(); }

    @Override public int getFrozenTicksToRun() { return c().remainingSteps(); }

    @Override
    public boolean isFrozen(Entity entity) {
        com.google.common.base.Preconditions.checkArgument(entity != null, "entity");
        TickControl c = c();
        return c.frozen() && !c.stepping() && !(entity instanceof Player);
    }
}
