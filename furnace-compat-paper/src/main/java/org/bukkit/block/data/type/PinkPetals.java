// Paper API 1.21.1 PinkPetals (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

public interface PinkPetals extends Directional {

    default int getFlowerAmount() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).intProp("flower_amount");
    }

    default void setFlowerAmount(int value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setIntProp("flower_amount", value);
    }

    default int getMinimumFlowerAmount() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).minProp("flower_amount");
    }

    default int getMaximumFlowerAmount() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).maxProp("flower_amount");
    }
}
