package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.ExplosiveState;
import org.domi.furnace.compat.paper.EntityStates;

/** Paper 1.21.1 CraftFireball 와 같은 자리의 중간 계층(T-264). 세기·불은 Paper AbstractHurtingProjectile.bukkitYield·isIncendiary. */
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

    @Override public org.bukkit.util.Vector getAcceleration() { return getVelocity(); }

    @Override public org.bukkit.util.Vector getDirection() { return getAcceleration(); }

    @Override public org.bukkit.util.Vector getPower() { return getAcceleration(); }

    @Override
    public void setAcceleration(org.bukkit.util.Vector acceleration) {
        if (acceleration == null) throw new IllegalArgumentException("Vector acceleration cannot be null");
        double x = acceleration.getX(), y = acceleration.getY(), z = acceleration.getZ(), len = acceleration.length();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.fireballAssignMovement(x, y, z, len), "Fireball#setAcceleration");
    }

    @Override
    public void setDirection(org.bukkit.util.Vector direction) {
        if (direction == null) throw new IllegalArgumentException("Vector direction cannot be null");
        if (direction.isZero()) {
            setVelocity(direction);
            setAcceleration(direction);
            return;
        }
        direction = direction.clone().normalize();
        setVelocity(direction.clone().multiply(getVelocity().length()));
        setAcceleration(direction.multiply(getAcceleration().length()));
    }

    @Override public void setPower(org.bukkit.util.Vector power) { setAcceleration(power); }
}
