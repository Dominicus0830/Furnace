package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** TADPOLE 의 감싸개(Paper CraftTadpole 이름·상위). */
public class CraftTadpole extends org.bukkit.craftbukkit.entity.CraftFish implements org.bukkit.entity.Tadpole {

    public CraftTadpole(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftTadpole(server, entity)}. */
    public CraftTadpole(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.frog.Tadpole entity) { super(server, entity); }

    private static final Class<MobState> M = MobState.class;

    @Override public int getAge() { return EntityStates.read(furnaceHandle(), M, MobState::tadpoleAge, 0, "Tadpole#getAge"); }

    @Override public void setAge(int age) { EntityStates.write(furnaceHandle(), M, s -> s.setTadpoleAge(age), "Tadpole#setAge"); }

    @Override public void setAgeLock(boolean ageLock) { EntityStates.write(furnaceHandle(), M, s -> s.setTadpoleAgeLocked(ageLock), "Tadpole#setAgeLock"); }

    @Override public boolean getAgeLock() { return EntityStates.read(furnaceHandle(), M, MobState::tadpoleAgeLocked, false, "Tadpole#getAgeLock"); }
}
