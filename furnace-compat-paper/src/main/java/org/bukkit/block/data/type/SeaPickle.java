// Paper API 1.21.1 SeaPickle (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Waterlogged;

public interface SeaPickle extends Waterlogged {

    default int getPickles() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).intProp("pickles");
    }

    default void setPickles(int value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setIntProp("pickles", value);
    }

    default int getMinimumPickles() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).minProp("pickles");
    }

    default int getMaximumPickles() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).maxProp("pickles");
    }
}
