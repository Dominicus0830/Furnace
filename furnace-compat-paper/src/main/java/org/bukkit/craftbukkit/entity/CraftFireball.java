package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.ExplosiveState;
import org.domi.furnace.compat.paper.EntityStates;

/** Paper 1.21.1 CraftFireball 와 같은 자리의 중간 계층(T-264). 세기·불은 Paper AbstractHurtingProjectile.bukkitYield·isIncendiary. */
public class CraftFireball extends org.bukkit.craftbukkit.entity.AbstractProjectile implements org.bukkit.entity.Fireball {

    private static final Class<ExplosiveState> X = ExplosiveState.class;

    public CraftFireball(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    @Override public float getYield() { return EntityStates.read(furnaceHandle(), X, ExplosiveState::yield, 1.0F, "Explosive#getYield"); }

    /** 큰 불덩이는 ExplosionPower 도 정수로 바꾼다(Paper CraftLargeFireball.setYield). */
    @Override public void setYield(float yield) { EntityStates.write(furnaceHandle(), X, s -> s.setYield(yield), "Explosive#setYield"); }

    @Override public boolean isIncendiary() { return EntityStates.read(furnaceHandle(), X, ExplosiveState::incendiary, true, "Explosive#isIncendiary"); }

    @Override public void setIsIncendiary(boolean isIncendiary) { EntityStates.write(furnaceHandle(), X, s -> s.setIncendiary(isIncendiary), "Explosive#setIsIncendiary"); }
}
