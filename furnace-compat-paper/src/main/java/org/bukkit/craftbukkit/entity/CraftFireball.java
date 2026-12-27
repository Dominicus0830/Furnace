package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.ExplosiveState;
import org.domi.furnace.compat.paper.EntityStates;

/** Paper CraftFireball 와 같은 자리의 중간 계층(T-264). 세기·불은 Paper AbstractHurtingProjectile.bukkitYield·isIncendiary. */
public class CraftFireball extends org.bukkit.craftbukkit.entity.AbstractProjectile implements org.bukkit.entity.Fireball {

    private static final Class<ExplosiveState> X = ExplosiveState.class;

    public CraftFireball(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftFireball(server, entity)}. */
    public CraftFireball(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.AbstractHurtingProjectile entity) { super(server, entity); }

    @Override public float getYield() { return EntityStates.read(furnaceHandle(), X, ExplosiveState::yield, 1.0F, "Explosive#getYield"); }

    /** 큰 불덩이는 ExplosionPower 도 정수로 바꾼다(Paper CraftLargeFireball.setYield). */
    @Override public void setYield(float yield) { EntityStates.write(furnaceHandle(), X, s -> s.setYield(yield), "Explosive#setYield"); }

    @Override public boolean isIncendiary() { return EntityStates.read(furnaceHandle(), X, ExplosiveState::incendiary, true, "Explosive#isIncendiary"); }

    @Override public void setIsIncendiary(boolean isIncendiary) { EntityStates.write(furnaceHandle(), X, s -> s.setIncendiary(isIncendiary), "Explosive#setIsIncendiary"); }

    private static final Class<org.domi.furnace.api.entity.ProjectileState> P = org.domi.furnace.api.entity.ProjectileState.class;

    /** 매 틱 더해지는 가속(바닐라 xPower·yPower·zPower). */
    @Override
    public org.bukkit.util.Vector getDirection() {
        double[] p = EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::fireballPower, new double[3], "Fireball#getDirection");
        return new org.bukkit.util.Vector(p[0], p[1], p[2]);
    }

    /** Paper: 난수를 조금 더한 방향으로 가속을 정하고(길이 0.1) 바로 알린다. */
    @Override
    public void setDirection(org.bukkit.util.Vector direction) {
        if (direction == null) throw new IllegalArgumentException("Vector direction cannot be null");
        double x = direction.getX(), y = direction.getY(), z = direction.getZ();
        EntityStates.write(furnaceHandle(), P, s -> s.setFireballDirection(x, y, z), "Fireball#setDirection");
    }
}
