package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** 나이가 있는 생물(CraftBukkit 계층 칸). 몸통은 Paper CraftAgeable 그대로. */
public abstract class CraftAgeable extends CraftCreature implements org.bukkit.entity.Ageable {

    /** 하위 종류가 부른다. */
    protected CraftAgeable(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftAgeable(server, entity)}. */
    public CraftAgeable(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.AgeableMob entity) { super(server, entity); }

    @Override public int getAge() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::age, 0, "Ageable#getAge"); }

    @Override public void setAge(int age) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setAge(age), "Ageable#setAge"); }

    @Override public void setAgeLock(boolean lock) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setAgeLocked(lock), "Ageable#setAgeLock"); }

    @Override public boolean getAgeLock() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::ageLocked, false, "Ageable#getAgeLock"); }

    @Override
    public void setBaby() {
        if (isAdult()) setAge(-24000);
    }

    @Override
    public void setAdult() {
        if (!isAdult()) setAge(0);
    }

    @Override public boolean isAdult() { return getAge() >= 0; }

    @Override public boolean canBreed() { return getAge() == 0; }

    @Override
    public void setBreed(boolean breed) {
        if (breed) setAge(0);
        else if (isAdult()) setAge(6000);
    }
}
