package org.bukkit.craftbukkit.block;

/** 블록 엔티티 ender_chest 의 블록 상태(Paper CraftEnderChest 이름). */
public class CraftEnderChest extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.EnderChest {

    public CraftEnderChest(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftEnderChest(org.bukkit.World world, net.minecraft.world.level.block.entity.EnderChestBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }
}
