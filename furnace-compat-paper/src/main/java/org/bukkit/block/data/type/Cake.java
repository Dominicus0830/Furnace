// Paper API 1.21.1 Cake (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface Cake extends BlockData {

    default int getBites() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).intProp("bites");
    }

    default void setBites(int value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setIntProp("bites", value);
    }

    default int getMaximumBites() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).maxProp("bites");
    }
}
