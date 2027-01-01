package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** POLAR_BEAR 의 감싸개(Paper CraftPolarBear 이름·상위). */
public class CraftPolarBear extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.PolarBear {

    public CraftPolarBear(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftPolarBear(server, entity)}. */
    public CraftPolarBear(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.PolarBear entity) { super(server, entity); }

    @Override public boolean isStanding() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::polarBearStanding, false, "PolarBear#isStanding"); }

    @Override public void setStanding(boolean standing) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setPolarBearStanding(standing), "PolarBear#setStanding"); }
}
