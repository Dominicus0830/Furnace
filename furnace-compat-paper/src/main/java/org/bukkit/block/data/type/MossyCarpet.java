// Paper API 1.21.3 MossyCarpet: 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;

public interface MossyCarpet extends BlockData {

    enum Height { NONE, LOW, TALL }

    default boolean isBottom() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("bottom");
    }

    default void setBottom(boolean value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("bottom", value);
    }

    default MossyCarpet.Height getHeight(BlockFace face) {
        return MossyCarpet.Height.valueOf(((org.domi.furnace.compat.paper.CompatBlockData) this).rawProp(side(face)).toUpperCase(java.util.Locale.ROOT));
    }

    default void setHeight(BlockFace face, MossyCarpet.Height height) {
        java.util.Objects.requireNonNull(height, "height");
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setRawProp(side(face), height.name().toLowerCase(java.util.Locale.ROOT));
    }

    private static String side(BlockFace face) {
        return switch (java.util.Objects.requireNonNull(face, "face")) {
            case NORTH, EAST, SOUTH, WEST -> face.name().toLowerCase(java.util.Locale.ROOT);
            default -> throw new IllegalArgumentException("Not a horizontal face: " + face);
        };
    }
}
