// Paper API 1.21.1 DecoratedPot (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Waterlogged;

public interface DecoratedPot extends Directional, Waterlogged {

    default boolean isCracked() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("cracked");
    }

    default void setCracked(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("cracked", value);
    }
}
