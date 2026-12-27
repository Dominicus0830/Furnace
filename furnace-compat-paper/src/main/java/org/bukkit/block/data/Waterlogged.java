package org.bukkit.block.data;

/** 물에 잠기는 블록. */
public interface Waterlogged extends BlockData {
    default boolean isWaterlogged() { return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("waterlogged"); }
    default void setWaterlogged(boolean value) { ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("waterlogged", value); }
}
