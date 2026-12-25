// Paper API 1.21.3 HangingMoss: 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface HangingMoss extends BlockData {

    default boolean isTip() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("tip");
    }

    default void setTip(boolean value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("tip", value);
    }
}
