package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** STRIDER 의 감싸개(Paper CraftStrider 이름·상위). */
public class CraftStrider extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Strider {

    public CraftStrider(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    @Override public boolean isShivering() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::striderShivering, false, "Strider#isShivering"); }

    @Override public void setShivering(boolean shivering) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setStriderShivering(shivering), "Strider#setShivering"); }
}
