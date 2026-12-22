// Paper API 1.21.1 Scaffolding (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Waterlogged;

public interface Scaffolding extends Waterlogged {

    default boolean isBottom() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("bottom");
    }

    default void setBottom(boolean value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("bottom", value);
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
}
