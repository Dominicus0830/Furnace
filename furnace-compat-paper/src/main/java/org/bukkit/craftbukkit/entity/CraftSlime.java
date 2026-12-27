package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** SLIME 의 감싸개(Paper CraftSlime 이름·상위). */
public class CraftSlime extends org.bukkit.craftbukkit.entity.CraftMob implements org.bukkit.entity.Slime, org.bukkit.craftbukkit.entity.CraftEnemy {

    public CraftSlime(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftSlime(server, entity)}. */
    public CraftSlime(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Slime entity) { super(server, entity); }

    private static final Class<MobState> M = MobState.class;

    @Override public int getSize() { return EntityStates.read(furnaceHandle(), M, MobState::slimeSize, 1, "Slime#getSize"); }

    @Override public void setSize(int size) { EntityStates.write(furnaceHandle(), M, s -> s.setSlimeSize(size), "Slime#setSize"); }

    @Override public boolean canWander() { return EntityStates.read(furnaceHandle(), M, MobState::slimeCanWander, true, "Slime#canWander"); }

    @Override public void setWander(boolean canWander) { EntityStates.write(furnaceHandle(), M, s -> s.setSlimeCanWander(canWander), "Slime#setWander"); }
}
