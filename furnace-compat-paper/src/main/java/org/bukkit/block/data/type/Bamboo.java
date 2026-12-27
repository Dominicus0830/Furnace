// Paper API 1.21.1 Bamboo (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Ageable;

public interface Bamboo extends Ageable, Sapling {

    enum Leaves { NONE, SMALL, LARGE }

    default Bamboo.Leaves getLeaves() {
        return Bamboo.Leaves.valueOf(((org.bukkit.craftbukkit.block.data.CraftBlockData) this).rawProp("leaves").toUpperCase(java.util.Locale.ROOT));
    }

    default void setLeaves(Bamboo.Leaves value) {
        java.util.Objects.requireNonNull(value, "value");
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setRawProp("leaves", value.name().toLowerCase(java.util.Locale.ROOT));
    }
}
