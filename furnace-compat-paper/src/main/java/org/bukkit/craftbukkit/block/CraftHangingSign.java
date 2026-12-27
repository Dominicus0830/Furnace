package org.bukkit.craftbukkit.block;

/** 블록 엔티티 hanging_sign 의 블록 상태(Paper CraftHangingSign 이름). */
public class CraftHangingSign extends org.bukkit.craftbukkit.block.CraftSign implements org.bukkit.block.HangingSign {

    public CraftHangingSign(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftHangingSign(org.bukkit.World world, net.minecraft.world.level.block.entity.HangingSignBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }
}
