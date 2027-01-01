package org.bukkit.craftbukkit.block;

/** 블록 엔티티 calibrated_sculk_sensor 의 블록 상태(Paper CraftCalibratedSculkSensor 이름). */
public class CraftCalibratedSculkSensor extends org.bukkit.craftbukkit.block.CraftSculkSensor implements org.bukkit.block.CalibratedSculkSensor {

    public CraftCalibratedSculkSensor(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftCalibratedSculkSensor(org.bukkit.World world, net.minecraft.world.level.block.entity.CalibratedSculkSensorBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }
}
