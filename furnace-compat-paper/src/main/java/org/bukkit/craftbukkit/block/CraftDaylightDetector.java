package org.bukkit.craftbukkit.block;

/** 블록 엔티티 daylight_detector 의 블록 상태(Paper CraftDaylightDetector 이름). */
public class CraftDaylightDetector extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.DaylightDetector {

    public CraftDaylightDetector(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftDaylightDetector(org.bukkit.World world, net.minecraft.world.level.block.entity.DaylightDetectorBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }
}
