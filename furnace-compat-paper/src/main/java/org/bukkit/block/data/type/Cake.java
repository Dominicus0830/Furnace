// Paper API 1.21.1 Cake (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface Cake extends BlockData {

    default int getBites() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).intProp("bites");
    }

    default void setBites(int value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setIntProp("bites", value);
    }

    default int getMaximumBites() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).maxProp("bites");
    }
}
