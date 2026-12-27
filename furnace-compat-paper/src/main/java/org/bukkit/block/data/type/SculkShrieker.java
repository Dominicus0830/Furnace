// Paper API 1.21.1 SculkShrieker (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Waterlogged;

public interface SculkShrieker extends Waterlogged {

    default boolean isCanSummon() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("can_summon");
    }

    default void setCanSummon(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("can_summon", value);
    }

    default boolean isShrieking() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("shrieking");
    }

    default void setShrieking(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("shrieking", value);
    }
}
