package org.bukkit.block.data.type;

import org.bukkit.block.data.BlockData;

/** 경작지. */
public interface Farmland extends BlockData {
    default int getMoisture() { return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).intProp("moisture"); }
    default void setMoisture(int moisture) { ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setIntProp("moisture", moisture); }
    default int getMaximumMoisture() { return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).maxProp("moisture"); }
}
