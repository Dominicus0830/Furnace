// Paper API 1.21.1 Leaves (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Waterlogged;

public interface Leaves extends Waterlogged {

    default boolean isPersistent() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("persistent");
    }

    default void setPersistent(boolean value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("persistent", value);
    }

    default int getDistance() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).intProp("distance");
    }

    default void setDistance(int value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setIntProp("distance", value);
    }

    default int getMaximumDistance() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).maxProp("distance");
    }

    default int getMinimumDistance() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).minProp("distance");
    }
}
