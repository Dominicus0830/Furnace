package org.bukkit.craftbukkit.block;

/** Paper CraftLootable 이름의 추상 칸. */
public abstract class CraftLootable extends org.bukkit.craftbukkit.block.CraftContainer implements org.bukkit.Nameable, org.bukkit.loot.Lootable, com.destroystokyo.paper.loottable.PaperLootableBlockInventory {

    protected CraftLootable(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    @Override public org.bukkit.loot.LootTable getLootTable() { return org.domi.furnace.compat.paper.CompatLoot.blockTable(this); }

    @Override public void setLootTable(org.bukkit.loot.LootTable table) { org.domi.furnace.compat.paper.CompatLoot.setBlockTable(this, table, org.domi.furnace.compat.paper.CompatLoot.blockSeed(this)); }

    @Override public void setLootTable(org.bukkit.loot.LootTable table, long seed) { org.domi.furnace.compat.paper.CompatLoot.setBlockTable(this, table, seed); }

    @Override public void setSeed(long seed) { org.domi.furnace.compat.paper.CompatLoot.setBlockTable(this, org.domi.furnace.compat.paper.CompatLoot.blockTable(this), seed); }

    @Override public long getSeed() { return org.domi.furnace.compat.paper.CompatLoot.blockSeed(this); }
}
