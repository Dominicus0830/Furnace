package org.bukkit.craftbukkit.entity;

/** HOPPER_MINECART 의 감싸개(Paper CraftMinecartHopper). */
public final class CraftMinecartHopper extends org.bukkit.craftbukkit.entity.CraftMinecartContainer implements org.bukkit.entity.minecart.HopperMinecart, com.destroystokyo.paper.loottable.PaperLootableEntityInventory {

    public CraftMinecartHopper(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftMinecartHopper(server, entity)}. */
    public CraftMinecartHopper(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.vehicle.MinecartHopper entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.VehicleState> V = org.domi.furnace.api.entity.VehicleState.class;

    @Override
    public boolean isEnabled() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), V, org.domi.furnace.api.entity.VehicleState::minecartHopperEnabled, true, "HopperMinecart#isEnabled"); }

    @Override
    public void setEnabled(boolean enabled) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), V, s -> s.setMinecartHopperEnabled(enabled), "HopperMinecart#setEnabled"); }

    @Override
    public int getPickupCooldown() { throw new UnsupportedOperationException("Hopper minecarts don't have cooldowns"); }

    @Override
    public void setPickupCooldown(int cooldown) { throw new UnsupportedOperationException("Hopper minecarts don't have cooldowns"); }

    @Override
    public org.bukkit.inventory.Inventory getInventory() { return org.domi.furnace.compat.paper.EntityInventories.of(this, furnaceHandle(), org.bukkit.event.inventory.InventoryType.HOPPER); }
}
