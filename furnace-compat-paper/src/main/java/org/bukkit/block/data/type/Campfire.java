// Paper API 1.21.1 Campfire (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Waterlogged;

public interface Campfire extends Directional, Lightable, Waterlogged {

    default boolean isSignalFire() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("signal_fire");
    }

    default void setSignalFire(boolean value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("signal_fire", value);
    }
}
