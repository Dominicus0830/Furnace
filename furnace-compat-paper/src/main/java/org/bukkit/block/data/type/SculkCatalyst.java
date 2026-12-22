// Paper API 1.21.1 SculkCatalyst (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface SculkCatalyst extends BlockData {

    default boolean isBloom() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("bloom");
    }

    default void setBloom(boolean value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("bloom", value);
    }
}
