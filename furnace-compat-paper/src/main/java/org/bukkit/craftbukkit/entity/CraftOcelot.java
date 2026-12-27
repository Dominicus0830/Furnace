package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** OCELOT 의 감싸개(Paper CraftOcelot 이름·상위). */
public class CraftOcelot extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Ocelot {

    public CraftOcelot(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftOcelot(server, entity)}. */
    public CraftOcelot(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Ocelot entity) { super(server, entity); }

    @Override public Type getCatType() { return Type.WILD_OCELOT; }

    @Override public void setCatType(Type type) { throw new UnsupportedOperationException("Cats are now a different entity!"); }

    @Override public boolean isTrusting() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::ocelotTrusting, false, "Ocelot#isTrusting"); }

    @Override public void setTrusting(boolean trust) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setOcelotTrusting(trust), "Ocelot#setTrusting"); }
}
