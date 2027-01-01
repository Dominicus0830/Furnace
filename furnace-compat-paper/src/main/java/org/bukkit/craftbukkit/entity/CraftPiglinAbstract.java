package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** Paper 1.21.1 CraftPiglinAbstract 와 같은 자리의 중간 계층(T-264). */
public class CraftPiglinAbstract extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.PiglinAbstract {

    public CraftPiglinAbstract(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftPiglinAbstract(server, entity)}. */
    public CraftPiglinAbstract(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.piglin.AbstractPiglin entity) { super(server, entity); }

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

    private static final Class<MobState> M = MobState.class;

    @Override public boolean isImmuneToZombification() { return EntityStates.read(furnaceHandle(), M, MobState::piglinImmune, false, "PiglinAbstract#isImmuneToZombification"); }

    @Override public void setImmuneToZombification(boolean flag) { EntityStates.write(furnaceHandle(), M, s -> s.setPiglinImmune(flag), "PiglinAbstract#setImmuneToZombification"); }

    @Override
    public int getConversionTime() {
        com.google.common.base.Preconditions.checkState(isConverting(), "Entity not converting");
        return EntityStates.read(furnaceHandle(), M, MobState::piglinConversionTime, 0, "PiglinAbstract#getConversionTime");
    }

    @Override public void setConversionTime(int time) { EntityStates.write(furnaceHandle(), M, s -> s.setPiglinConversionTime(time), "PiglinAbstract#setConversionTime"); }

    @Override public boolean isConverting() { return EntityStates.read(furnaceHandle(), M, MobState::piglinConverting, false, "PiglinAbstract#isConverting"); }

    @Override public boolean isBaby() { return EntityStates.read(furnaceHandle(), M, MobState::piglinBaby, false, "PiglinAbstract#isBaby"); }

    @Override public void setBaby(boolean flag) { EntityStates.write(furnaceHandle(), M, s -> s.setPiglinBaby(flag), "PiglinAbstract#setBaby"); }
}
