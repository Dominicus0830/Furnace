package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

/** ZOMBIE_VILLAGER 의 감싸개(Paper CraftVillagerZombie 이름·상위). 변환은 치료(주민으로). */
public class CraftVillagerZombie extends org.bukkit.craftbukkit.entity.CraftZombie implements org.bukkit.entity.ZombieVillager {

    private static final Class<MobState> M = MobState.class;

    public CraftVillagerZombie(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    @Override public boolean isConverting() { return EntityStates.read(furnaceHandle(), M, MobState::villagerCureConverting, false, "ZombieVillager#isConverting"); }

    @Override
    public int getConversionTime() {
        Preconditions.checkState(isConverting(), "Entity not converting");
        return EntityStates.read(furnaceHandle(), M, MobState::villagerCureTime, -1, "ZombieVillager#getConversionTime");
    }

    @Override public void setConversionTime(int time) { setConversionTime(time, true); }

    @Override
    public void setConversionTime(int time, boolean broadcastEntityEffect) {
        EntityStates.write(furnaceHandle(), M, s -> s.setVillagerCureTime(time, broadcastEntityEffect), "ZombieVillager#setConversionTime");
    }

    @Override
    public org.bukkit.OfflinePlayer getConversionPlayer() {
        java.util.UUID id = EntityStates.read(furnaceHandle(), M, MobState::villagerCurePlayer, null, "ZombieVillager#getConversionPlayer");
        return id == null ? null : org.bukkit.Bukkit.getOfflinePlayer(id);
    }

    @Override
    public void setConversionPlayer(org.bukkit.OfflinePlayer conversionPlayer) {
        if (!isConverting()) return;
        java.util.UUID id = conversionPlayer == null ? null : conversionPlayer.getUniqueId();
        EntityStates.write(furnaceHandle(), M, s -> s.setVillagerCurePlayer(id), "ZombieVillager#setConversionPlayer");
    }
}
