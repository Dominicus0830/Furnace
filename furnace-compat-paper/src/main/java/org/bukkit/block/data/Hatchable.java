// Paper API 1.21.1 Hatchable (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data;

public interface Hatchable extends BlockData {

    default int getHatch() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).intProp("hatch");
    }

    default void setHatch(int value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setIntProp("hatch", value);
    }

    default int getMaximumHatch() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).maxProp("hatch");
    }
}
