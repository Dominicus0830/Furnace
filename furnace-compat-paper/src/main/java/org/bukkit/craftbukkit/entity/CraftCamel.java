package org.bukkit.craftbukkit.entity;

/** CAMEL 의 감싸개(Paper CraftCamel 이름·상위). */
public class CraftCamel extends org.bukkit.craftbukkit.entity.CraftAbstractHorse implements org.bukkit.entity.Camel {

    public CraftCamel(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    @Override
    public boolean isSitting() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::sitting, false, "Camel#isSitting"); }

    @Override
    public void setSitting(boolean sitting) {
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, s -> s.setSitting(sitting), "Camel#setSitting");
    }
}
