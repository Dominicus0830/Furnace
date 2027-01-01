package org.bukkit.craftbukkit.entity;

/** ALLAY 의 감싸개(Paper CraftAllay 이름·상위). */
public class CraftAllay extends org.bukkit.craftbukkit.entity.CraftCreature implements org.bukkit.entity.Allay {

    public CraftAllay(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftAllay(server, entity)}. */
    public CraftAllay(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.allay.Allay entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    @Override public org.bukkit.inventory.Inventory getInventory() { return org.domi.furnace.compat.paper.EntityInventories.of(this, furnaceHandle()); }

    @Override public boolean canDuplicate() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::allayCanDuplicate, false, "Allay#canDuplicate"); }

    @Override public void setCanDuplicate(boolean canDuplicate) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setAllayCanDuplicate(canDuplicate), "Allay#setCanDuplicate"); }

    @Override public long getDuplicationCooldown() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::allayDuplicationCooldown, 0L, "Allay#getDuplicationCooldown"); }

    @Override public void setDuplicationCooldown(long cooldownTicks) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setAllayDuplicationCooldown(cooldownTicks), "Allay#setDuplicationCooldown"); }

    @Override public void resetDuplicationCooldown() { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::allayResetDuplicationCooldown, "Allay#resetDuplicationCooldown"); }

    @Override public boolean isDancing() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::allayDancing, false, "Allay#isDancing"); }

    @Override
    public void startDancing(org.bukkit.Location location) {
        com.google.common.base.Preconditions.checkArgument(location != null, "Location cannot be null");
        com.google.common.base.Preconditions.checkArgument(location.getBlock().getType().equals(org.bukkit.Material.JUKEBOX), "The Block in the Location need to be a JukeBox");
        org.domi.furnace.api.world.BlockPos pos = new org.domi.furnace.api.world.BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.allayStartDancingAt(pos), "Allay#startDancing");
    }

    @Override public void startDancing() { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::allayStartDancing, "Allay#startDancing"); }

    @Override public void stopDancing() { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::allayStopDancing, "Allay#stopDancing"); }

    @Override
    public org.bukkit.entity.Allay duplicateAllay() {
        java.util.UUID id = org.domi.furnace.compat.paper.EntityStates.change(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::allayDuplicate, null, "Allay#duplicateAllay");
        return id == null ? null : (org.bukkit.entity.Allay) org.bukkit.Bukkit.getEntity(id);
    }

    @Override
    public org.bukkit.Location getJukebox() {
        org.domi.furnace.api.world.BlockPos p = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::allayJukebox, null, "Allay#getJukebox");
        return p == null ? null : new org.bukkit.Location(getWorld(), p.x(), p.y(), p.z());
    }
}
