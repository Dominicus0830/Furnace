package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** CAMEL 의 감싸개(Paper CraftCamel 이름·상위). */
public class CraftCamel extends org.bukkit.craftbukkit.entity.CraftAbstractHorse implements org.bukkit.entity.Camel {

    public CraftCamel(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftCamel(server, entity)}. */
    public CraftCamel(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.camel.Camel entity) { super(server, entity); }

    @Override
    public boolean isSitting() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::sitting, false, "Camel#isSitting"); }

    @Override
    public void setSitting(boolean sitting) {
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, s -> s.setSitting(sitting), "Camel#setSitting");
    }

    @Override public boolean isDashing() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::camelDashing, false, "Camel#isDashing"); }

    @Override public void setDashing(boolean dashing) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setCamelDashing(dashing), "Camel#setDashing"); }
}
