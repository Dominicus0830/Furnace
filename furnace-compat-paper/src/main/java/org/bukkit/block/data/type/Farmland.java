package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

/** 경작지. */
public interface Farmland extends BlockData {
    default int getMoisture() { return ((org.domi.furnace.compat.paper.CompatBlockData) this).intProp("moisture"); }
    default void setMoisture(int moisture) { ((org.domi.furnace.compat.paper.CompatBlockData) this).setIntProp("moisture", moisture); }
    default int getMaximumMoisture() { return ((org.domi.furnace.compat.paper.CompatBlockData) this).maxProp("moisture"); }
}
