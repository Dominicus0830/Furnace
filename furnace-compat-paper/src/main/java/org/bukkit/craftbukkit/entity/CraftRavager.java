package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** RAVAGER 의 감싸개(Paper CraftRavager 이름·상위). */
public class CraftRavager extends org.bukkit.craftbukkit.entity.CraftRaider implements org.bukkit.entity.Ravager {

    public CraftRavager(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftRavager(server, entity)}. */
    public CraftRavager(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Ravager entity) { super(server, entity); }

    private static final Class<MobState> M = MobState.class;

    @Override public int getAttackTicks() { return EntityStates.read(furnaceHandle(), M, MobState::ravagerAttackTicks, 0, "Ravager#getAttackTicks"); }

    @Override public void setAttackTicks(int ticks) { EntityStates.write(furnaceHandle(), M, s -> s.setRavagerAttackTicks(ticks), "Ravager#setAttackTicks"); }

    @Override public int getStunnedTicks() { return EntityStates.read(furnaceHandle(), M, MobState::ravagerStunnedTicks, 0, "Ravager#getStunnedTicks"); }

    @Override public void setStunnedTicks(int ticks) { EntityStates.write(furnaceHandle(), M, s -> s.setRavagerStunnedTicks(ticks), "Ravager#setStunnedTicks"); }

    @Override public int getRoarTicks() { return EntityStates.read(furnaceHandle(), M, MobState::ravagerRoarTicks, 0, "Ravager#getRoarTicks"); }

    @Override public void setRoarTicks(int ticks) { EntityStates.write(furnaceHandle(), M, s -> s.setRavagerRoarTicks(ticks), "Ravager#setRoarTicks"); }
}
