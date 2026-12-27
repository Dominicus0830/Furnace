package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** IRON_GOLEM 의 감싸개(Paper CraftIronGolem 이름·상위). */
public class CraftIronGolem extends org.bukkit.craftbukkit.entity.CraftGolem implements org.bukkit.entity.IronGolem {

    public CraftIronGolem(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftIronGolem(server, entity)}. */
    public CraftIronGolem(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.IronGolem entity) { super(server, entity); }

    @Override public boolean isPlayerCreated() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::ironGolemPlayerCreated, false, "IronGolem#isPlayerCreated"); }

    @Override public void setPlayerCreated(boolean value) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setIronGolemPlayerCreated(value), "IronGolem#setPlayerCreated"); }
}
