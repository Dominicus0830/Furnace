package org.bukkit.craftbukkit.entity;

import org.domi.furnace.compat.paper.EntityStates;

/** Paper 1.21.1 CraftMinecartContainer 와 같은 자리의 중간 계층(T-264). */
public abstract class CraftMinecartContainer extends org.bukkit.craftbukkit.entity.CraftMinecart implements com.destroystokyo.paper.loottable.PaperLootableEntityInventory {

    protected CraftMinecartContainer(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftMinecartContainer(server, entity)}. */
    public CraftMinecartContainer(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.vehicle.AbstractMinecart entity) { super(server, entity); }

    // Paper CraftMinecartContainer/CraftChestBoat: 열지 않은 전리품 표(LootTable·LootTableSeed).
    public org.bukkit.loot.LootTable getLootTable() { return org.domi.furnace.compat.paper.CompatLoot.table(EntityStates.read(furnaceHandle(), VS, org.domi.furnace.api.entity.VehicleState::lootTable, null, "CraftMinecartContainer#getLootTable")); }

    public void setLootTable(org.bukkit.loot.LootTable table) { String k = org.domi.furnace.compat.paper.CompatLoot.key(table); EntityStates.write(furnaceHandle(), VS, s -> s.setLootTable(k), "CraftMinecartContainer#setLootTable"); }

    public void setLootTable(org.bukkit.loot.LootTable table, long seed) { setLootTable(table); setSeed(seed); }

    public void setSeed(long seed) { EntityStates.write(furnaceHandle(), VS, s -> s.setLootSeed(seed), "CraftMinecartContainer#setSeed"); }

    public long getSeed() { return EntityStates.read(furnaceHandle(), VS, org.domi.furnace.api.entity.VehicleState::lootSeed, 0L, "CraftMinecartContainer#getSeed"); }

    private static final Class<org.domi.furnace.api.entity.VehicleState> VS = org.domi.furnace.api.entity.VehicleState.class;

    public org.bukkit.entity.Entity getEntity() { return this; }
}
