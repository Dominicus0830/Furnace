package org.bukkit.craftbukkit.entity;

/** EYE_OF_ENDER 의 감싸개(Paper CraftEnderSignal 이름·상위). */
public class CraftEnderSignal extends org.bukkit.craftbukkit.entity.CraftEntity implements org.bukkit.entity.EnderSignal {

    private static final Class<org.domi.furnace.api.entity.ObjectState> O = org.domi.furnace.api.entity.ObjectState.class;

    public CraftEnderSignal(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftEnderSignal(server, entity)}. */
    public CraftEnderSignal(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.EyeOfEnder entity) { super(server, entity); }

    @Override
    public org.bukkit.Location getTargetLocation() {
        double[] t = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::eyeTarget, new double[3], "EnderSignal#getTargetLocation");
        org.bukkit.Location here = getLocation();
        return new org.bukkit.Location(getWorld(), t[0], t[1], t[2], here.getYaw(), here.getPitch());
    }

    @Override
    public void setTargetLocation(org.bukkit.Location location) { setTargetLocation(location, true); }

    @Override
    public void setTargetLocation(org.bukkit.Location location, boolean update) {
        com.google.common.base.Preconditions.checkArgument(getWorld().equals(location.getWorld()), "Cannot target EnderSignal across worlds");
        org.domi.furnace.api.world.BlockPos p = new org.domi.furnace.api.world.BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), O, s -> s.eyeSignalTo(p, update), "EnderSignal#setTargetLocation");
    }

    @Override public boolean getDropItem() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::eyeDropItem, false, "EnderSignal#getDropItem"); }

    @Override public void setDropItem(boolean shouldDropItem) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), O, s -> s.setEyeDropItem(shouldDropItem), "EnderSignal#setDropItem"); }

    @Override
    public org.bukkit.inventory.ItemStack getItem() {
        org.domi.furnace.api.item.ItemStack f = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::eyeItem, org.domi.furnace.api.item.ItemStack.EMPTY, "EnderSignal#getItem");
        return org.domi.furnace.compat.paper.CompatItems.copyOf(f);
    }

    @Override
    public void setItem(org.bukkit.inventory.ItemStack item) {
        org.domi.furnace.api.item.ItemStack f = item == null ? org.domi.furnace.api.item.ItemStack.EMPTY : org.domi.furnace.compat.paper.CompatItems.toFurnace(item);
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), O, s -> s.setEyeItem(f), "EnderSignal#setItem");
    }

    @Override public int getDespawnTimer() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), O, org.domi.furnace.api.entity.ObjectState::eyeDespawnTimer, 0, "EnderSignal#getDespawnTimer"); }

    @Override public void setDespawnTimer(int timer) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), O, s -> s.setEyeDespawnTimer(timer), "EnderSignal#setDespawnTimer"); }
}
