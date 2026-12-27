package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** ZOMBIE 의 감싸개(Paper CraftZombie 이름·상위). */
public class CraftZombie extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Zombie {

    public CraftZombie(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftZombie(server, entity)}. */
    public CraftZombie(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Zombie entity) { super(server, entity); }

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

    @Override public boolean isBaby() { return org.domi.furnace.compat.paper.BabyFlagAge.baby(furnaceHandle()); }

    @Override public void setBaby(boolean flag) { org.domi.furnace.compat.paper.BabyFlagAge.setBaby(furnaceHandle(), flag); }

    @Override public boolean isVillager() { return this instanceof org.bukkit.entity.ZombieVillager; }

    @Override public void setVillager(boolean flag) { throw new UnsupportedOperationException("Not supported."); }

    @Override public org.bukkit.entity.Villager.Profession getVillagerProfession() { return null; }

    @Override public void setVillagerProfession(org.bukkit.entity.Villager.Profession profession) { throw new UnsupportedOperationException("Not supported."); }

    @Override public boolean isConverting() { return isDrowning(); }

    @Override
    public int getConversionTime() {
        Preconditions.checkState(isConverting(), "Entity not converting");
        return EntityStates.read(furnaceHandle(), M, MobState::zombieConversionTime, -1, "Zombie#getConversionTime");
    }

    /** Paper: 음수면 변환 시간 -1·변환 깃발 끔, 아니면 물속 변환 시작. */
    @Override
    public void setConversionTime(int time) {
        if (time < 0) stopDrowning();
        else startDrowning(time);
    }

    @Override public boolean isDrowning() { return EntityStates.read(furnaceHandle(), M, MobState::zombieDrowning, false, "Zombie#isDrowning"); }

    @Override public void startDrowning(int drownedConversionTime) { EntityStates.write(furnaceHandle(), M, s -> s.startZombieDrowning(drownedConversionTime), "Zombie#startDrowning"); }

    @Override public void stopDrowning() { EntityStates.write(furnaceHandle(), M, MobState::stopZombieDrowning, "Zombie#stopDrowning"); }

    @Override public boolean shouldBurnInDay() { return EntityStates.read(furnaceHandle(), M, MobState::zombieBurnsInDay, true, "Zombie#shouldBurnInDay"); }

    @Override public void setShouldBurnInDay(boolean shouldBurnInDay) { EntityStates.write(furnaceHandle(), M, s -> s.setZombieBurnsInDay(shouldBurnInDay), "Zombie#setShouldBurnInDay"); }

    /** Paper: 몹의 공격 자세(aggressive). */
    @Override public boolean isArmsRaised() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::aggressive, false, "Zombie#isArmsRaised"); }

    @Override public void setArmsRaised(boolean raised) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, s -> s.setAggressive(raised), "Zombie#setArmsRaised"); }

    @Override public boolean supportsBreakingDoors() { return EntityStates.read(furnaceHandle(), M, MobState::zombieSupportsBreakingDoors, true, "Zombie#supportsBreakingDoors"); }

    @Override public boolean canBreakDoors() { return EntityStates.read(furnaceHandle(), M, MobState::zombieCanBreakDoors, false, "Zombie#canBreakDoors"); }

    @Override public void setCanBreakDoors(boolean flag) { EntityStates.write(furnaceHandle(), M, s -> s.setZombieCanBreakDoors(flag), "Zombie#setCanBreakDoors"); }
}
