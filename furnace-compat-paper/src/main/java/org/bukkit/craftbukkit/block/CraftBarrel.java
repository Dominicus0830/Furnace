package org.bukkit.craftbukkit.block;

/** 블록 엔티티 barrel 의 블록 상태(Paper CraftBarrel 이름). */
public class CraftBarrel extends org.bukkit.craftbukkit.block.CraftLootable implements org.bukkit.block.Barrel {

    public CraftBarrel(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftBarrel(org.bukkit.World world, net.minecraft.world.level.block.entity.BarrelBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }
}
