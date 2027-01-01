package org.bukkit.craftbukkit.block;

/** 블록 엔티티 decorated_pot 의 블록 상태(Paper CraftDecoratedPot 이름). */
public class CraftDecoratedPot extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.DecoratedPot {

    public CraftDecoratedPot(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftDecoratedPot(org.bukkit.World world, net.minecraft.world.level.block.entity.DecoratedPotBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    private static final String BRICK = "minecraft:brick";

    @Override public org.bukkit.loot.LootTable getLootTable() { return org.domi.furnace.compat.paper.CompatLoot.blockTable(this); }

    @Override public void setLootTable(org.bukkit.loot.LootTable table) { org.domi.furnace.compat.paper.CompatLoot.setBlockTable(this, table, org.domi.furnace.compat.paper.CompatLoot.blockSeed(this)); }

    @Override public void setLootTable(org.bukkit.loot.LootTable table, long seed) { org.domi.furnace.compat.paper.CompatLoot.setBlockTable(this, table, seed); }

    @Override public void setSeed(long seed) { org.domi.furnace.compat.paper.CompatLoot.setBlockTable(this, org.domi.furnace.compat.paper.CompatLoot.blockTable(this), seed); }

    @Override public long getSeed() { return org.domi.furnace.compat.paper.CompatLoot.blockSeed(this); }
}
