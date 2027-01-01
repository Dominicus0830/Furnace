package org.bukkit.craftbukkit.block;

/** 블록 엔티티 blast_furnace 의 블록 상태(Paper CraftBlastFurnace 이름). */
public class CraftBlastFurnace extends org.bukkit.craftbukkit.block.CraftFurnace implements org.bukkit.block.BlastFurnace {

    public CraftBlastFurnace(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftBlastFurnace(org.bukkit.World world, net.minecraft.world.level.block.entity.BlastFurnaceBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }
}
