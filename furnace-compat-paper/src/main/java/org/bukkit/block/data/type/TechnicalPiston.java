// Paper API 1.21.1 TechnicalPiston (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;

public interface TechnicalPiston extends Directional {

    enum Type { NORMAL, STICKY }

    default TechnicalPiston.Type getType() {
        return TechnicalPiston.Type.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("type").toUpperCase(java.util.Locale.ROOT));
    }

    default void setType(TechnicalPiston.Type value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("type", value.name().toLowerCase(java.util.Locale.ROOT));
    }
}
