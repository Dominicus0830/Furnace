// Paper API 1.21.1 StructureBlock (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

public interface StructureBlock extends BlockData {

    enum Mode { SAVE, LOAD, CORNER, DATA }

    default StructureBlock.Mode getMode() {
        return StructureBlock.Mode.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("mode").toUpperCase(java.util.Locale.ROOT));
    }

    default void setMode(StructureBlock.Mode value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("mode", value.name().toLowerCase(java.util.Locale.ROOT));
    }
}
