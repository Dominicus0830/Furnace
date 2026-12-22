// Paper API 1.21.1 Sapling (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface Sapling extends BlockData {

    default int getStage() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).intProp("stage");
    }

    default void setStage(int value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setIntProp("stage", value);
    }

    default int getMaximumStage() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).maxProp("stage");
    }
}
