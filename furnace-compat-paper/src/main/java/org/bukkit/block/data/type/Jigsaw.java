// Paper API 1.21.1 Jigsaw (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface Jigsaw extends BlockData {

    enum Orientation { DOWN_EAST, DOWN_NORTH, DOWN_SOUTH, DOWN_WEST, UP_EAST, UP_NORTH, UP_SOUTH, UP_WEST, WEST_UP, EAST_UP, NORTH_UP, SOUTH_UP }

    default Jigsaw.Orientation getOrientation() {
        return Jigsaw.Orientation.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("orientation").toUpperCase(java.util.Locale.ROOT));
    }

    default void setOrientation(Jigsaw.Orientation value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("orientation", value.name().toLowerCase(java.util.Locale.ROOT));
    }
}
