// Paper API 1.21.1 Beehive (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

public interface Beehive extends Directional {

    default int getHoneyLevel() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).intProp("honey_level");
    }

    default void setHoneyLevel(int value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setIntProp("honey_level", value);
    }

    default int getMaximumHoneyLevel() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).maxProp("honey_level");
    }
}
