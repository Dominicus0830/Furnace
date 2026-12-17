package org.bukkit.craftbukkit.entity;

/** CHEST_BOAT 의 감싸개(Paper CraftChestBoat 이름·상위). */
public class CraftChestBoat extends org.bukkit.craftbukkit.entity.CraftBoat implements org.bukkit.entity.ChestBoat {

    public CraftChestBoat(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    @Override
    public org.bukkit.inventory.Inventory getInventory() { return org.domi.furnace.compat.paper.EntityInventories.of(this, furnaceHandle()); }
}
