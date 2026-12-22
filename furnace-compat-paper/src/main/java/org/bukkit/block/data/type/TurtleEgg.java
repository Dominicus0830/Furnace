// Paper API 1.21.1 TurtleEgg (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Hatchable;

public interface TurtleEgg extends Hatchable {

    default int getEggs() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).intProp("eggs");
    }

    default void setEggs(int value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setIntProp("eggs", value);
    }

    default int getMinimumEggs() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).minProp("eggs");
    }

    default int getMaximumEggs() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).maxProp("eggs");
    }
}
