// Paper API 1.21.1 Gate (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Openable;
import org.bukkit.block.data.Powerable;

public interface Gate extends Directional, Openable, Powerable {

    default boolean isInWall() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("in_wall");
    }

    default void setInWall(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("in_wall", value);
    }
}
