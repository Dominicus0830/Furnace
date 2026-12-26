// CREAKING 의 감싸개(Paper CraftCreaking 이름·상위).
package org.bukkit.craftbukkit.entity;

/** 집(크리킹 심장)·깨우기·재우기는 소유 스레드의 상태를 쓴다. */
public class CraftCreaking extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Creaking {

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    public CraftCreaking(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    @Override
    public void activate(org.bukkit.entity.Player player) {
        com.google.common.base.Preconditions.checkArgument(player != null, "player cannot be null");
        java.util.UUID id = player.getUniqueId();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.creakingActivate(id), "Creaking#activate");
    }

    @Override
    public void deactivate() {
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::creakingDeactivate, "Creaking#deactivate");
    }

    @Override
    public org.bukkit.Location getHome() {
        org.domi.furnace.api.world.BlockPos home = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M,
                org.domi.furnace.api.entity.MobState::creakingHome, null, "Creaking#getHome");
        return home == null ? null : new org.bukkit.Location(getWorld(), home.x(), home.y(), home.z());
    }

    @Override
    public boolean isActive() {
        return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::creakingActive, false, "Creaking#isActive");
    }
}
