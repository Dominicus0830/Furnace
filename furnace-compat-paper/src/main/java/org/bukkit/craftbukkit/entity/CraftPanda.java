package org.bukkit.craftbukkit.entity;

/** PANDA 의 감싸개(Paper CraftPanda 이름·상위). */
public class CraftPanda extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Panda {

    public CraftPanda(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    @Override
    public boolean isSitting() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::sitting, false, "Panda#isSitting"); }

    @Override
    public void setSitting(boolean sitting) {
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, s -> s.setSitting(sitting), "Panda#setSitting");
    }
}
