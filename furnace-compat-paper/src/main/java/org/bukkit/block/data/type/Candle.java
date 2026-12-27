// Paper API 1.21.1 Candle (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Waterlogged;

public interface Candle extends Lightable, Waterlogged {

    default int getCandles() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).intProp("candles");
    }

    default void setCandles(int value) {
        ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setIntProp("candles", value);
    }

    default int getMaximumCandles() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).maxProp("candles");
    }

    default int getMinimumCandles() {
        return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).minProp("candles");
    }
}
