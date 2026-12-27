package org.bukkit.craftbukkit.block;

/** 블록 엔티티 enchanting_table 의 블록 상태(Paper CraftEnchantingTable 이름). */
public class CraftEnchantingTable extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.EnchantingTable {

    public CraftEnchantingTable(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftEnchantingTable(org.bukkit.World world, net.minecraft.world.level.block.entity.EnchantmentTableBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }
}
