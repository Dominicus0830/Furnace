package org.bukkit.block.data;

import java.util.Set;
import org.bukkit.block.BlockFace;

/** 방향(facing)이 있는 블록. */
public interface Directional extends BlockData {
    default BlockFace getFacing() { return BlockFace.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("facing").toUpperCase(java.util.Locale.ROOT)); }
    default void setFacing(BlockFace face) {
        java.util.Objects.requireNonNull(face, "face");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("facing", face.name().toLowerCase(java.util.Locale.ROOT));
    }
    default Set<BlockFace> getFaces() {
        java.util.EnumSet<BlockFace> faces = java.util.EnumSet.noneOf(BlockFace.class);
        for (String v : ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).propValues("facing")) faces.add(BlockFace.valueOf(v.toUpperCase(java.util.Locale.ROOT)));
        return java.util.Collections.unmodifiableSet(faces);
    }
}
