package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** PUFFERFISH 의 감싸개(Paper CraftPufferFish 이름·상위). */
public class CraftPufferFish extends org.bukkit.craftbukkit.entity.CraftFish implements org.bukkit.entity.PufferFish {

    public CraftPufferFish(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftPufferFish(server, entity)}. */
    public CraftPufferFish(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Pufferfish entity) { super(server, entity); }

    @Override public int getPuffState() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::pufferfishPuffState, 0, "PufferFish#getPuffState"); }

    @Override public void setPuffState(int state) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setPufferfishPuffState(state), "PufferFish#setPuffState"); }
}
