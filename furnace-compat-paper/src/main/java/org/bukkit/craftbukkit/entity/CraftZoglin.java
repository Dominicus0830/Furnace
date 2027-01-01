package org.bukkit.craftbukkit.entity;

import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** ZOGLIN 의 감싸개(Paper CraftZoglin 이름·상위). */
public class CraftZoglin extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Zoglin {

    public CraftZoglin(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftZoglin(server, entity)}. */
    public CraftZoglin(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Zoglin entity) { super(server, entity); }

    // Bukkit Ageable: 아기 깃발만 있는 몹(Paper 와 같은 몸통 — BabyFlagAge).
    @Override public int getAge() { return org.domi.furnace.compat.paper.BabyFlagAge.age(furnaceHandle()); }

    @Override public void setAge(int age) { org.domi.furnace.compat.paper.BabyFlagAge.setAge(furnaceHandle(), age); }

    @Override public void setAgeLock(boolean lock) {}

    @Override public boolean getAgeLock() { return false; }

    @Override public void setBaby() { org.domi.furnace.compat.paper.BabyFlagAge.setBaby(furnaceHandle(), true); }

    @Override public void setAdult() { org.domi.furnace.compat.paper.BabyFlagAge.setBaby(furnaceHandle(), false); }

    @Override public boolean isAdult() { return !org.domi.furnace.compat.paper.BabyFlagAge.baby(furnaceHandle()); }

    @Override public boolean canBreed() { return false; }

    @Override public void setBreed(boolean breed) {}

    @Override public boolean isBaby() { return EntityStates.read(furnaceHandle(), MobState.class, MobState::zoglinBaby, false, "Zoglin#isBaby"); }

    @Override public void setBaby(boolean flag) { EntityStates.write(furnaceHandle(), MobState.class, s -> s.setZoglinBaby(flag), "Zoglin#setBaby"); }
}
