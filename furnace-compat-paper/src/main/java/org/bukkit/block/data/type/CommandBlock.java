// Paper API 1.21.1 CommandBlock (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

public interface CommandBlock extends Directional {

    default boolean isConditional() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("conditional");
    }

    default void setConditional(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("conditional", value);
    }
}
