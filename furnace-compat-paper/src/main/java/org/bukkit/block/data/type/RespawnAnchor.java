// Paper API 1.21.1 RespawnAnchor (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface RespawnAnchor extends BlockData {

    default int getCharges() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).intProp("charges");
    }

    default void setCharges(int value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setIntProp("charges", value);
    }

    default int getMaximumCharges() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).maxProp("charges");
    }
}
