// Paper API 1.21.1 BrewingStand (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import java.util.Set;
import org.bukkit.block.data.BlockData;

public interface BrewingStand extends BlockData {

    default boolean hasBottle(int index) {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("has_bottle_" + index);
    }

    default void setBottle(int index,  boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("has_bottle_" + index, value);
    }

    default Set<Integer> getBottles() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).trueIndexes("has_bottle_", getMaximumBottles());
    }

    default int getMaximumBottles() {
        return 3;
    }
}
