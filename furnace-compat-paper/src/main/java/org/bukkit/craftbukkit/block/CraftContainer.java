package org.bukkit.craftbukkit.block;

/** Paper CraftContainer 이름의 추상 칸. */
public abstract class CraftContainer extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.Container {

    protected CraftContainer(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftContainer(org.bukkit.World world, net.minecraft.world.level.block.entity.BaseContainerBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }
}
