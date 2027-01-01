package org.bukkit.block.data;

/** 눈이 덮이는 블록. */
public interface Snowable extends BlockData {
    default boolean isSnowy() { return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("snowy"); }
    default void setSnowy(boolean value) { ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("snowy", value); }
}
