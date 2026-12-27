// Paper API 1.21.1 Piston (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

public interface Piston extends Directional {

    default boolean isExtended() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("extended");
    }

    default void setExtended(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("extended", value);
    }
}
