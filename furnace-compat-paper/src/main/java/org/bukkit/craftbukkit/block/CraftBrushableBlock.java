package org.bukkit.craftbukkit.block;

/** 블록 엔티티 brushable_block 의 블록 상태(Paper CraftBrushableBlock 이름). */
public class CraftBrushableBlock extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.BrushableBlock {

    public CraftBrushableBlock(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftBrushableBlock(org.bukkit.World world, net.minecraft.world.level.block.entity.BrushableBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    @Override public org.bukkit.loot.LootTable getLootTable() { return org.domi.furnace.compat.paper.CompatLoot.blockTable(this); }

    @Override public void setLootTable(org.bukkit.loot.LootTable table) { org.domi.furnace.compat.paper.CompatLoot.setBlockTable(this, table, org.domi.furnace.compat.paper.CompatLoot.blockSeed(this)); }

    @Override public void setLootTable(org.bukkit.loot.LootTable table, long seed) { org.domi.furnace.compat.paper.CompatLoot.setBlockTable(this, table, seed); }

    @Override public void setSeed(long seed) { org.domi.furnace.compat.paper.CompatLoot.setBlockTable(this, org.domi.furnace.compat.paper.CompatLoot.blockTable(this), seed); }

    @Override public long getSeed() { return org.domi.furnace.compat.paper.CompatLoot.blockSeed(this); }

    @Override
    public org.bukkit.inventory.ItemStack getItem() {
        var tag = snapshotNbt().get("item") instanceof org.domi.furnace.api.nbt.NbtCompound c ? c : null;
        var stack = tag == null ? null : org.domi.furnace.compat.nms.NmsChunks.bridge().itemFromNbt(tag);
        return stack == null ? new org.bukkit.inventory.ItemStack(org.bukkit.Material.AIR) : org.domi.furnace.compat.paper.CompatItems.copyOf(stack);
    }

    /** 바닐라 saveAdditional: 빈 아이템은 "item" 을 적지 않는다. */
    @Override
    public void setItem(org.bukkit.inventory.ItemStack item) {
        var api = org.domi.furnace.compat.paper.CompatItems.toFurnace(item);
        if (api == null || api.isEmpty()) snapshotNbt().remove("item");
        else snapshotNbt().putCompound("item", org.domi.furnace.compat.nms.NmsChunks.bridge().itemToNbt(api));
    }
}
