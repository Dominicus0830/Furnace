// Paper API 1.21.1 Repeater (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Powerable;

public interface Repeater extends Directional, Powerable {

    default int getDelay() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).intProp("delay");
    }

    default void setDelay(int value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setIntProp("delay", value);
    }

    default int getMinimumDelay() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).minProp("delay");
    }

    default int getMaximumDelay() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).maxProp("delay");
    }

    default boolean isLocked() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("locked");
    }

    default void setLocked(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("locked", value);
    }
}
