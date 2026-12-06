package org.bukkit.craftbukkit.entity;

/** FOX 의 감싸개(Paper CraftFox 이름·상위). */
public class CraftFox extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Fox {

    public CraftFox(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    @Override
    public boolean isSitting() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::sitting, false, "Fox#isSitting"); }

    @Override
    public void setSitting(boolean sitting) {
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, s -> s.setSitting(sitting), "Fox#setSitting");
    }
}
