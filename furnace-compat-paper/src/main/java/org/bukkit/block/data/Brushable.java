// Paper API 1.21.1 Brushable (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data;

public interface Brushable extends BlockData {

    default int getDusted() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).intProp("dusted");
    }

    default void setDusted(int value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setIntProp("dusted", value);
    }

    default int getMaximumDusted() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).maxProp("dusted");
    }
}
