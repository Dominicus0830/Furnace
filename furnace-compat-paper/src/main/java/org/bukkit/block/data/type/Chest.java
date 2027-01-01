// Paper API 1.21.1 Chest (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Waterlogged;

public interface Chest extends Directional, Waterlogged {

    enum Type { SINGLE, LEFT, RIGHT }

    default Chest.Type getType() {
        return Chest.Type.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("type").toUpperCase(java.util.Locale.ROOT));
    }

    default void setType(Chest.Type value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("type", value.name().toLowerCase(java.util.Locale.ROOT));
    }
}
