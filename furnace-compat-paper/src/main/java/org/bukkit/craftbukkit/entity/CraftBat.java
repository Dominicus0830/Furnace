package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** BAT 의 감싸개(Paper CraftBat 이름·상위). */
public class CraftBat extends org.bukkit.craftbukkit.entity.CraftAmbient implements org.bukkit.entity.Bat {

    public CraftBat(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftBat(server, entity)}. */
    public CraftBat(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.ambient.Bat entity) { super(server, entity); }

    private static final Class<MobState> M = MobState.class;

    @Override public boolean isAwake() { return EntityStates.read(furnaceHandle(), M, MobState::batAwake, true, "Bat#isAwake"); }

    @Override public void setAwake(boolean state) { EntityStates.write(furnaceHandle(), M, s -> s.setBatAwake(state), "Bat#setAwake"); }

    /** Paper: MCUtil.toLocation(level, targetPosition) — 칸 좌표 그대로(0.5 안 더함). */
    @Override
    public org.bukkit.Location getTargetLocation() {
        org.domi.furnace.api.world.BlockPos p = EntityStates.read(furnaceHandle(), M, MobState::batTarget, null, "Bat#getTargetLocation");
        return p == null ? null : new org.bukkit.Location(getWorld(), p.x(), p.y(), p.z());
    }

    @Override
    public void setTargetLocation(org.bukkit.Location location) {
        org.domi.furnace.api.world.BlockPos p = location == null ? null : new org.domi.furnace.api.world.BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        EntityStates.write(furnaceHandle(), M, s -> s.setBatTarget(p), "Bat#setTargetLocation");
    }
}
