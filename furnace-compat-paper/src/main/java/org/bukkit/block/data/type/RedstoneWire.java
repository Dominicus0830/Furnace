// Paper API 1.21.1 RedstoneWire (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import java.util.Set;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.AnaloguePowerable;

public interface RedstoneWire extends AnaloguePowerable {

    enum Connection { UP, SIDE, NONE }

    default RedstoneWire.Connection getFace(BlockFace face) {
        return RedstoneWire.Connection.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp(face.name().toLowerCase(java.util.Locale.ROOT)).toUpperCase(java.util.Locale.ROOT));
    }

    default void setFace(BlockFace face,  RedstoneWire.Connection value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp(face.name().toLowerCase(java.util.Locale.ROOT), value.name().toLowerCase(java.util.Locale.ROOT));
    }

    default Set<BlockFace> getAllowedFaces() {
        return java.util.Collections.unmodifiableSet(java.util.EnumSet.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST));
    }
}
