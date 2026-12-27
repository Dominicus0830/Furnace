package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

import org.domi.furnace.api.entity.MobState;

/** PHANTOM 의 감싸개(Paper CraftPhantom 이름·상위). */
public class CraftPhantom extends org.bukkit.craftbukkit.entity.CraftFlying implements org.bukkit.entity.Phantom, org.bukkit.craftbukkit.entity.CraftEnemy {

    public CraftPhantom(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftPhantom(server, entity)}. */
    public CraftPhantom(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.Phantom entity) { super(server, entity); }

    private static final Class<MobState> M = MobState.class;

    private org.bukkit.Location at(org.domi.furnace.api.world.BlockPos p) { return p == null ? null : new org.bukkit.Location(getWorld(), p.x(), p.y(), p.z()); }

    private static org.domi.furnace.api.world.BlockPos pos(org.bukkit.Location l) { return new org.domi.furnace.api.world.BlockPos(l.getBlockX(), l.getBlockY(), l.getBlockZ()); }

    @Override public int getSize() { return EntityStates.read(furnaceHandle(), M, MobState::phantomSize, 0, "Phantom#getSize"); }

    @Override public void setSize(int sz) { EntityStates.write(furnaceHandle(), M, s -> s.setPhantomSize(sz), "Phantom#setSize"); }

    @Override public java.util.UUID getSpawningEntity() { return EntityStates.read(furnaceHandle(), M, MobState::phantomSpawningEntity, null, "Phantom#getSpawningEntity"); }

    @Override public boolean shouldBurnInDay() { return EntityStates.read(furnaceHandle(), M, MobState::phantomShouldBurnInDay, true, "Phantom#shouldBurnInDay"); }

    @Override public void setShouldBurnInDay(boolean shouldBurnInDay) { EntityStates.write(furnaceHandle(), M, s -> s.setPhantomShouldBurnInDay(shouldBurnInDay), "Phantom#setShouldBurnInDay"); }

    @Override public org.bukkit.Location getAnchorLocation() { return at(EntityStates.read(furnaceHandle(), M, MobState::phantomAnchor, null, "Phantom#getAnchorLocation")); }

    @Override
    public void setAnchorLocation(org.bukkit.Location location) {
        com.google.common.base.Preconditions.checkArgument(location != null, "location cannot be null");
        org.domi.furnace.api.world.BlockPos p = pos(location);
        EntityStates.write(furnaceHandle(), M, s -> s.setPhantomAnchor(p), "Phantom#setAnchorLocation");
    }
}
