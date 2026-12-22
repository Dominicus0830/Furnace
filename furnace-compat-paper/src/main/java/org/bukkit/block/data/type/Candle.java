// Paper API 1.21.1 Candle (gen-part9): 값은 CompatBlockData 의 바닐라 속성에서 읽고 쓴다.
package org.bukkit.block.data.type;

import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Waterlogged;

public interface Candle extends Lightable, Waterlogged {

    default int getCandles() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).intProp("candles");
    }

    default void setCandles(int value) {
        ((org.domi.furnace.compat.paper.CompatBlockData) this).setIntProp("candles", value);
    }

    default int getMaximumCandles() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).maxProp("candles");
    }

    default int getMinimumCandles() {
        return ((org.domi.furnace.compat.paper.CompatBlockData) this).minProp("candles");
    }
}
