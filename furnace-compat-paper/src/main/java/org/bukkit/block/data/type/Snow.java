// Paper API 1.21.1 Snow (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface Snow extends BlockData {

    default int getLayers() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).intProp("layers");
    }

    default void setLayers(int value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setIntProp("layers", value);
    }

    default int getMinimumLayers() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).minProp("layers");
    }

    default int getMaximumLayers() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).maxProp("layers");
    }
}
