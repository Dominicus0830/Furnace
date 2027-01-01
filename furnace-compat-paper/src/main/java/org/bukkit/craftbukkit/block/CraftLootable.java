package org.bukkit.craftbukkit.block;

/** Paper CraftLootable 이름의 추상 칸. */
public abstract class CraftLootable extends org.bukkit.craftbukkit.block.CraftContainer implements org.bukkit.Nameable, org.bukkit.loot.Lootable, com.destroystokyo.paper.loottable.PaperLootableBlockInventory {

    protected CraftLootable(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftLootable(org.bukkit.World world, net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    /** 놓인 블록 엔티티(없으면 이 상태의 스냅숏). */
    @Override
    public net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity getTileEntity() {
        var live = furnaceLive();
        return live != null ? live : (net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity) super.getTileEntity();
    }

    private net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity furnaceLive() {
        if (!isPlaced()) return null;
        var level = ((org.bukkit.craftbukkit.CraftWorld) getWorld()).getHandle();
        return level.getBlockEntity(new net.minecraft.core.BlockPos(getX(), getY(), getZ())) instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity be ? be : null;
    }

    /** 다시 채우기 기록은 놓인 블록의 것을 바로 고친다(Paper 1.20.1). 아직 놓이지 않은 상태는 사본에 적어 둔다. */
    @Override
    public org.domi.furnace.compat.paper.CompatLoot.Data furnaceLootData() {
        return furnaceLive() == null ? org.domi.furnace.compat.paper.CompatLoot.blockData(this) : com.destroystokyo.paper.loottable.PaperLootableBlockInventory.super.furnaceLootData();
    }

    @Override public org.bukkit.loot.LootTable getLootTable() { return org.domi.furnace.compat.paper.CompatLoot.blockTable(this); }

    @Override public void setLootTable(org.bukkit.loot.LootTable table) { org.domi.furnace.compat.paper.CompatLoot.setBlockTable(this, table, org.domi.furnace.compat.paper.CompatLoot.blockSeed(this)); }

    @Override public void setLootTable(org.bukkit.loot.LootTable table, long seed) { org.domi.furnace.compat.paper.CompatLoot.setBlockTable(this, table, seed); }

    @Override public void setSeed(long seed) { org.domi.furnace.compat.paper.CompatLoot.setBlockTable(this, org.domi.furnace.compat.paper.CompatLoot.blockTable(this), seed); }

    @Override public long getSeed() { return org.domi.furnace.compat.paper.CompatLoot.blockSeed(this); }
}
