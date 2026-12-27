package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** DOLPHIN 의 감싸개(Paper CraftDolphin 이름·상위). */
public class CraftDolphin extends org.bukkit.craftbukkit.entity.CraftWaterMob implements org.bukkit.entity.Dolphin {

    public CraftDolphin(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftDolphin(server, entity)}. */
    public CraftDolphin(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Dolphin entity) { super(server, entity); }

    private static final Class<MobState> M = MobState.class;

    private org.bukkit.Location at(org.domi.furnace.api.world.BlockPos p) { return p == null ? null : new org.bukkit.Location(getWorld(), p.x(), p.y(), p.z()); }

    private static org.domi.furnace.api.world.BlockPos pos(org.bukkit.Location l) { return new org.domi.furnace.api.world.BlockPos(l.getBlockX(), l.getBlockY(), l.getBlockZ()); }

    @Override public void setHasFish(boolean hasFish) { EntityStates.write(furnaceHandle(), M, s -> s.setDolphinHasFish(hasFish), "Dolphin#setHasFish"); }

    @Override public boolean hasFish() { return EntityStates.read(furnaceHandle(), M, MobState::dolphinHasFish, false, "Dolphin#hasFish"); }

    @Override public int getMoistness() { return EntityStates.read(furnaceHandle(), M, MobState::dolphinMoistness, 2400, "Dolphin#getMoistness"); }

    @Override public void setMoistness(int moistness) { EntityStates.write(furnaceHandle(), M, s -> s.setDolphinMoistness(moistness), "Dolphin#setMoistness"); }

    @Override public org.bukkit.Location getTreasureLocation() { return at(EntityStates.read(furnaceHandle(), M, MobState::dolphinTreasure, null, "Dolphin#getTreasureLocation")); }

    @Override
    public void setTreasureLocation(org.bukkit.Location location) {
        org.domi.furnace.api.world.BlockPos p = pos(location);
        EntityStates.write(furnaceHandle(), M, s -> s.setDolphinTreasure(p), "Dolphin#setTreasureLocation");
    }
}
