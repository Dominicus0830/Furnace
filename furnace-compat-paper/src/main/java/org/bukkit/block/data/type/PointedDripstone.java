// Paper API 1.21.1 PointedDripstone (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import java.util.Set;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Waterlogged;

public interface PointedDripstone extends Waterlogged {

    enum Thickness { TIP_MERGE, TIP, FRUSTUM, MIDDLE, BASE }

    default BlockFace getVerticalDirection() {
        return BlockFace.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("vertical_direction").toUpperCase(java.util.Locale.ROOT));
    }

    default void setVerticalDirection(BlockFace value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("vertical_direction", value.name().toLowerCase(java.util.Locale.ROOT));
    }

    default Set<BlockFace> getVerticalDirections() {
        return java.util.Collections.unmodifiableSet(java.util.EnumSet.of(BlockFace.UP, BlockFace.DOWN));
    }

    default PointedDripstone.Thickness getThickness() {
        return PointedDripstone.Thickness.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("thickness").toUpperCase(java.util.Locale.ROOT));
    }

    default void setThickness(PointedDripstone.Thickness value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("thickness", value.name().toLowerCase(java.util.Locale.ROOT));
    }
}
