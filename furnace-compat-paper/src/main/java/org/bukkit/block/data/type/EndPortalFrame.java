// Paper API 1.21.1 EndPortalFrame (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

public interface EndPortalFrame extends Directional {

    default boolean hasEye() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("eye");
    }

    default void setEye(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("eye", value);
    }
}
