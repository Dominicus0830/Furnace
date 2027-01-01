// Paper API 1.21.1 Door (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Openable;
import org.bukkit.block.data.Powerable;

public interface Door extends Bisected, Directional, Openable, Powerable {

    enum Hinge { LEFT, RIGHT }

    default Door.Hinge getHinge() {
        return Door.Hinge.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("hinge").toUpperCase(java.util.Locale.ROOT));
    }

    default void setHinge(Door.Hinge value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("hinge", value.name().toLowerCase(java.util.Locale.ROOT));
    }
}
