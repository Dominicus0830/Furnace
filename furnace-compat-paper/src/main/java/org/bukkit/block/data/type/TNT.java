// Paper API 1.21.1 TNT (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface TNT extends BlockData {

    default boolean isUnstable() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("unstable");
    }

    default void setUnstable(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("unstable", value);
    }
}
