// Paper API 1.21.1 Dispenser (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

public interface Dispenser extends Directional {

    default boolean isTriggered() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("triggered");
    }

    default void setTriggered(boolean value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("triggered", value);
    }
}
