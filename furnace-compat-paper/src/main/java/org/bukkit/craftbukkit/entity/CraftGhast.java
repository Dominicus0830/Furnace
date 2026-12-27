package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** GHAST 의 감싸개(Paper CraftGhast 이름·상위). */
public class CraftGhast extends org.bukkit.craftbukkit.entity.CraftFlying implements org.bukkit.entity.Ghast, org.bukkit.craftbukkit.entity.CraftEnemy {

    public CraftGhast(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftGhast(server, entity)}. */
    public CraftGhast(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Ghast entity) { super(server, entity); }

    @Override public boolean isCharging() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::ghastCharging, false, "Ghast#isCharging"); }

    @Override public void setCharging(boolean charging) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setGhastCharging(charging), "Ghast#setCharging"); }

    @Override public int getExplosionPower() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::ghastExplosionPower, 1, "Ghast#getExplosionPower"); }

    @Override
    public void setExplosionPower(int explosionPower) {
        if (explosionPower < 0 || explosionPower > 127) throw new IllegalArgumentException("The explosion power has to be between 0 and 127");
        EntityStates.write(furnaceHandle(), MobState.class, s -> s.setGhastExplosionPower(explosionPower), "Ghast#setExplosionPower");
    }
}
