// Paper API 1.21.1 DaylightDetector (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.AnaloguePowerable;

public interface DaylightDetector extends AnaloguePowerable {

    default boolean isInverted() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("inverted");
    }

    default void setInverted(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("inverted", value);
    }
}
