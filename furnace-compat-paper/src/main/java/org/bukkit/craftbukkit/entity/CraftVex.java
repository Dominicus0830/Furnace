package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** VEX 의 감싸개(Paper CraftVex 이름·상위). */
public class CraftVex extends org.bukkit.craftbukkit.entity.CraftMonster implements org.bukkit.entity.Vex {

    public CraftVex(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftVex(server, entity)}. */
    public CraftVex(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Vex entity) { super(server, entity); }

    private static final Class<MobState> M = MobState.class;

    private org.bukkit.Location at(org.domi.furnace.api.world.BlockPos p) { return p == null ? null : new org.bukkit.Location(getWorld(), p.x(), p.y(), p.z()); }

    private static org.domi.furnace.api.world.BlockPos pos(org.bukkit.Location l) { return new org.domi.furnace.api.world.BlockPos(l.getBlockX(), l.getBlockY(), l.getBlockZ()); }

    @Override
    public org.bukkit.entity.Mob getSummoner() {
        java.util.UUID id = EntityStates.read(furnaceHandle(), M, MobState::vexSummoner, null, "Vex#getSummoner");
        return id == null ? null : (org.bukkit.entity.Mob) org.bukkit.Bukkit.getEntity(id);
    }

    @Override
    public void setSummoner(org.bukkit.entity.Mob summoner) {
        java.util.UUID id = summoner == null ? null : summoner.getUniqueId();
        EntityStates.write(furnaceHandle(), M, s -> s.setVexSummoner(id), "Vex#setSummoner");
    }

    @Override public boolean hasLimitedLifetime() { return EntityStates.read(furnaceHandle(), M, MobState::vexHasLimitedLife, false, "Vex#hasLimitedLifetime"); }

    @Override public void setLimitedLifetime(boolean hasLimitedLifetime) { EntityStates.write(furnaceHandle(), M, s -> s.setVexHasLimitedLife(hasLimitedLifetime), "Vex#setLimitedLifetime"); }

    @Override public int getLimitedLifetimeTicks() { return EntityStates.read(furnaceHandle(), M, MobState::vexLimitedLifeTicks, 0, "Vex#getLimitedLifetimeTicks"); }

    @Override public void setLimitedLifetimeTicks(int ticks) { EntityStates.write(furnaceHandle(), M, s -> s.setVexLimitedLifeTicks(ticks), "Vex#setLimitedLifetimeTicks"); }

    @Override public boolean isCharging() { return EntityStates.read(furnaceHandle(), M, MobState::vexCharging, false, "Vex#isCharging"); }

    @Override public void setCharging(boolean charging) { EntityStates.write(furnaceHandle(), M, s -> s.setVexCharging(charging), "Vex#setCharging"); }

    @Override public org.bukkit.Location getBound() { return at(EntityStates.read(furnaceHandle(), M, MobState::vexBound, null, "Vex#getBound")); }

    @Override
    public void setBound(org.bukkit.Location location) {
        if (location != null) com.google.common.base.Preconditions.checkArgument(getWorld().equals(location.getWorld()), "The bound world cannot be different to the entity's world.");
        org.domi.furnace.api.world.BlockPos p = location == null ? null : pos(location);
        EntityStates.write(furnaceHandle(), M, s -> s.setVexBound(p), "Vex#setBound");
    }

    @Override public int getLifeTicks() { return getLimitedLifetimeTicks(); }

    @Override public void setLifeTicks(int lifeTicks) { EntityStates.write(furnaceHandle(), M, s -> s.setVexLifeTicks(lifeTicks), "Vex#setLifeTicks"); }

    @Override public boolean hasLimitedLife() { return hasLimitedLifetime(); }
}
