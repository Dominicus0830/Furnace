// Paper API 1.21.1 Comparator (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Powerable;

public interface Comparator extends Directional, Powerable {

    enum Mode { COMPARE, SUBTRACT }

    default Comparator.Mode getMode() {
        return Comparator.Mode.valueOf(((org.domi.furnace.compat.paper.CompatBlockData) this).rawProp("mode").toUpperCase(java.util.Locale.ROOT));
    }

    default void setMode(Comparator.Mode value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setRawProp("mode", value.name().toLowerCase(java.util.Locale.ROOT));
    }
}
