package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftPiglinAbstract 와 같은 자리의 중간 계층(T-264). */
public class CraftPiglinAbstract extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.PiglinAbstract {

    public CraftPiglinAbstract(org.domi.furnace.api.entity.Mob handle) { super(handle); }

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
}
