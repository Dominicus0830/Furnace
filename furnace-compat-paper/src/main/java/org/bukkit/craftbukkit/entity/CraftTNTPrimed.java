package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.ExplosiveState;
import org.domi.furnace.compat.paper.EntityStates;

/** TNT 의 감싸개(Paper CraftTNTPrimed 이름·상위). */
public class CraftTNTPrimed extends org.bukkit.craftbukkit.entity.CraftEntity implements org.bukkit.entity.TNTPrimed {

    private static final Class<ExplosiveState> X = ExplosiveState.class;

    public CraftTNTPrimed(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    @Override public float getYield() { return EntityStates.read(furnaceHandle(), X, ExplosiveState::yield, 4.0F, "Explosive#getYield"); }

    @Override public void setYield(float yield) { EntityStates.write(furnaceHandle(), X, s -> s.setYield(yield), "Explosive#setYield"); }

    @Override public boolean isIncendiary() { return EntityStates.read(furnaceHandle(), X, ExplosiveState::incendiary, false, "Explosive#isIncendiary"); }

    @Override public void setIsIncendiary(boolean isIncendiary) { EntityStates.write(furnaceHandle(), X, s -> s.setIncendiary(isIncendiary), "Explosive#setIsIncendiary"); }
}
