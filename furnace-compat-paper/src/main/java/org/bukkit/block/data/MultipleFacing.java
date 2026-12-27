package org.bukkit.block.data;

import java.util.Set;
import org.bukkit.block.BlockFace;

/** 여러 면(north·east·south·west·up·down)이 켜지고 꺼지는 블록(울타리·덩굴·불·철사 등). */
public interface MultipleFacing extends BlockData {
    private static String prop(BlockFace face) {
        return switch (face) {
            case NORTH, EAST, SOUTH, WEST, UP, DOWN -> face.name().toLowerCase(java.util.Locale.ROOT);
            default -> throw new IllegalArgumentException("Invalid face, only cardinal directions and up or down are allowed!");
        };
    }
    default boolean hasFace(BlockFace face) { return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp(prop(face)); }
    default void setFace(BlockFace face, boolean has) { ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp(prop(face), has); }
    default Set<BlockFace> getFaces() {
        java.util.EnumSet<BlockFace> faces = java.util.EnumSet.noneOf(BlockFace.class);
        for (BlockFace f : getAllowedFaces()) if (hasFace(f)) faces.add(f);
        return java.util.Collections.unmodifiableSet(faces);
    }
    default Set<BlockFace> getAllowedFaces() {
        java.util.EnumSet<BlockFace> faces = java.util.EnumSet.noneOf(BlockFace.class);
        for (BlockFace f : new BlockFace[] {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST, BlockFace.UP, BlockFace.DOWN}) {
            if (((org.bukkit.craftbukkit.block.data.CraftBlockData) this).hasProp(prop(f))) faces.add(f);
        }
        return java.util.Collections.unmodifiableSet(faces);
    }
}
