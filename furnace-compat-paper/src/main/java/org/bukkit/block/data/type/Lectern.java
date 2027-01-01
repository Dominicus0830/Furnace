// Paper API 1.21.1 Lectern (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Powerable;

public interface Lectern extends Directional, Powerable {

    default boolean hasBook() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("has_book");
    }
}
