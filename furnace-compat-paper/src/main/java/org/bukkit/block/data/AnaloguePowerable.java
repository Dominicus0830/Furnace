// Paper API 1.21.1 AnaloguePowerable (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data;

public interface AnaloguePowerable extends BlockData {

    default int getPower() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).intProp("power");
    }

    default void setPower(int value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setIntProp("power", value);
    }

    default int getMaximumPower() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).maxProp("power");
    }
}
