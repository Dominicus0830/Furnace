// Paper API 1.21.1 Jukebox (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface Jukebox extends BlockData {

    default boolean hasRecord() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("has_record");
    }
}
