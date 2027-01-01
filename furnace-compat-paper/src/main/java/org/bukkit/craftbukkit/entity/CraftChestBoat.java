package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

/** CHEST_BOAT 의 감싸개(Paper CraftChestBoat 이름·상위). */
public abstract class CraftChestBoat extends org.bukkit.craftbukkit.entity.CraftBoat implements org.bukkit.entity.ChestBoat, com.destroystokyo.paper.loottable.PaperLootableEntityInventory {

    protected CraftChestBoat(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper CraftChestBoat#getHandle. */
    @Override
    public net.minecraft.world.entity.vehicle.AbstractChestBoat getHandle() { return (net.minecraft.world.entity.vehicle.AbstractChestBoat) super.getHandle(); }

    /** Paper {@code CraftChestBoat(server, entity)}. */
    public CraftChestBoat(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.vehicle.AbstractChestBoat entity) { super(server, entity); }

    @Override
    public org.bukkit.inventory.Inventory getInventory() { return org.domi.furnace.compat.paper.EntityInventories.of(this, furnaceHandle()); }

    // Paper CraftMinecartContainer/CraftChestBoat: 열지 않은 전리품 표(LootTable·LootTableSeed).
    @Override public org.bukkit.loot.LootTable getLootTable() { return org.domi.furnace.compat.paper.CompatLoot.table(EntityStates.read(furnaceHandle(), VS, org.domi.furnace.api.entity.VehicleState::lootTable, null, "CraftChestBoat#getLootTable")); }

    @Override public void setLootTable(org.bukkit.loot.LootTable table) { String k = org.domi.furnace.compat.paper.CompatLoot.key(table); EntityStates.write(furnaceHandle(), VS, s -> s.setLootTable(k), "CraftChestBoat#setLootTable"); }

    @Override public void setLootTable(org.bukkit.loot.LootTable table, long seed) { setLootTable(table); setSeed(seed); }

    @Override public void setSeed(long seed) { EntityStates.write(furnaceHandle(), VS, s -> s.setLootSeed(seed), "CraftChestBoat#setSeed"); }

    @Override public long getSeed() { return EntityStates.read(furnaceHandle(), VS, org.domi.furnace.api.entity.VehicleState::lootSeed, 0L, "CraftChestBoat#getSeed"); }

    private static final Class<org.domi.furnace.api.entity.VehicleState> VS = org.domi.furnace.api.entity.VehicleState.class;

    public org.bukkit.entity.Entity getEntity() { return this; }
}
