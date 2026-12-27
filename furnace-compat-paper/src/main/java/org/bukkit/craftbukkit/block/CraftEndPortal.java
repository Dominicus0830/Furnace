package org.bukkit.craftbukkit.block;

/** 블록 엔티티 end_portal 의 블록 상태(Paper CraftEndPortal 이름). */
public class CraftEndPortal extends org.bukkit.craftbukkit.block.CraftBlockEntityState implements org.bukkit.block.TileState {

    public CraftEndPortal(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftEndPortal(org.bukkit.World world, net.minecraft.world.level.block.entity.TheEndPortalBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }
}
