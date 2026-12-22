// Paper API 1.21.1 CaveVinesPlant (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface CaveVinesPlant extends BlockData {

    default boolean isBerries() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("berries");
    }

    default void setBerries(boolean value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("berries", value);
    }
}
