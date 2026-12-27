// Paper API 1.21.1 Hopper (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

public interface Hopper extends Directional {

    default boolean isEnabled() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("enabled");
    }

    default void setEnabled(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("enabled", value);
    }
}
