// Paper API 1.21.1 Wall (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Waterlogged;

public interface Wall extends Waterlogged {

    enum Height { NONE, LOW, TALL }

    default boolean isUp() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("up");
    }

    default void setUp(boolean value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("up", value);
    }

    default Wall.Height getHeight(BlockFace face) {
        return Wall.Height.valueOf(((org.domi.furnace.compat.paper.CompatBlockData) this).rawProp(face.name().toLowerCase(java.util.Locale.ROOT)).toUpperCase(java.util.Locale.ROOT));
    }

    default void setHeight(BlockFace face,  Wall.Height value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setRawProp(face.name().toLowerCase(java.util.Locale.ROOT), value.name().toLowerCase(java.util.Locale.ROOT));
    }
}
