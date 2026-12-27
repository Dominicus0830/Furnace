// Paper API 1.21.1 ChiseledBookshelf (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import java.util.Set;
import org.bukkit.block.data.Directional;

public interface ChiseledBookshelf extends Directional {

    default boolean isSlotOccupied(int index) {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("slot_" + index + "_occupied");
    }

    default void setSlotOccupied(int index,  boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("slot_" + index + "_occupied", value);
    }

    default Set<Integer> getOccupiedSlots() {
        java.util.Set<Integer> out = new java.util.LinkedHashSet<>();
        for (int i = 0; i < getMaximumOccupiedSlots(); i++) if (isSlotOccupied(i)) out.add(i);
        return java.util.Collections.unmodifiableSet(out);
    }

    default int getMaximumOccupiedSlots() {
        return 6;
    }
}
