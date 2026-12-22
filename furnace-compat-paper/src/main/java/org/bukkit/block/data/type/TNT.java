// Paper API 1.21.1 TNT (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface TNT extends BlockData {

    default boolean isUnstable() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("unstable");
    }

    default void setUnstable(boolean value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("unstable", value);
    }
}
