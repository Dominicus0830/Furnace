package org.bukkit.craftbukkit.entity;

/** CHEST_MINECART 의 감싸개(Paper CraftMinecartChest 이름·상위). */
public class CraftMinecartChest extends org.bukkit.craftbukkit.entity.CraftMinecartContainer implements org.bukkit.entity.minecart.StorageMinecart, com.destroystokyo.paper.loottable.PaperLootableEntityInventory {

    public CraftMinecartChest(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftMinecartChest(server, entity)}. */
    public CraftMinecartChest(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.vehicle.MinecartChest entity) { super(server, entity); }

    @Override
    public org.bukkit.inventory.Inventory getInventory() { return org.domi.furnace.compat.paper.EntityInventories.of(this, furnaceHandle()); }
}
