// Paper API 1.21.1 BubbleColumn (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface BubbleColumn extends BlockData {

    default boolean isDrag() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("drag");
    }

    default void setDrag(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("drag", value);
    }
}
