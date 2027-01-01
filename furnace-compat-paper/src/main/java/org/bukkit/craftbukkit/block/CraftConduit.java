package org.bukkit.craftbukkit.block;

/** 블록 엔티티 conduit 의 블록 상태(Paper CraftConduit 이름). */
public class CraftConduit extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.Conduit {

    public CraftConduit(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftConduit(org.bukkit.World world, net.minecraft.world.level.block.entity.ConduitBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }
}
