package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** ENDERMITE 의 감싸개(Paper CraftEndermite 이름·상위). */
public class CraftEndermite extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Endermite {

    public CraftEndermite(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftEndermite(server, entity)}. */
    public CraftEndermite(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Endermite entity) { super(server, entity); }

    @Override public int getLifetimeTicks() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::endermiteLifetime, 0, "Endermite#getLifetimeTicks"); }

    @Override public void setLifetimeTicks(int ticks) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setEndermiteLifetime(ticks), "Endermite#setLifetimeTicks"); }

    @Override public boolean isPlayerSpawned() { return false; }

    @Override public void setPlayerSpawned(boolean playerSpawned) { }
}
