// Paper API 1.21.1 Hatchable (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data;

public interface Hatchable extends BlockData {

    default int getHatch() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).intProp("hatch");
    }

    default void setHatch(int value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setIntProp("hatch", value);
    }

    default int getMaximumHatch() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).maxProp("hatch");
    }
}
