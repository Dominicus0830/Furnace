package org.bukkit.craftbukkit.block;

/** 블록 엔티티 smoker 의 블록 상태(Paper CraftSmoker 이름). */
public class CraftSmoker extends org.bukkit.craftbukkit.block.CraftFurnace implements org.bukkit.block.Smoker {

    public CraftSmoker(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftSmoker(org.bukkit.World world, net.minecraft.world.level.block.entity.SmokerBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }
}
