package org.bukkit.block.data;

import org.bukkit.block.BlockFace;

/** 16방향 회전(rotation)이 있는 블록(표지판·머리 등). */
public interface Rotatable extends BlockData {
    BlockFace[] ROTATION_FACES = { BlockFace.SOUTH, BlockFace.SOUTH_SOUTH_WEST, BlockFace.SOUTH_WEST, BlockFace.WEST_SOUTH_WEST, BlockFace.WEST, BlockFace.WEST_NORTH_WEST, BlockFace.NORTH_WEST, BlockFace.NORTH_NORTH_WEST, BlockFace.NORTH, BlockFace.NORTH_NORTH_EAST, BlockFace.NORTH_EAST, BlockFace.EAST_NORTH_EAST, BlockFace.EAST, BlockFace.EAST_SOUTH_EAST, BlockFace.SOUTH_EAST, BlockFace.SOUTH_SOUTH_EAST };
    default BlockFace getRotation() { return ROTATION_FACES[((org.bukkit.craftbukkit.block.data.CraftBlockData) this).intProp("rotation")]; }
    default void setRotation(BlockFace rotation) {
        java.util.Objects.requireNonNull(rotation, "rotation");
        for (int i = 0; i < ROTATION_FACES.length; i++) if (ROTATION_FACES[i] == rotation) { ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setIntProp("rotation", i); return; }
        throw new IllegalArgumentException("Invalid rotation " + rotation + ". Must be one of the 16 compass directions");
    }
}
