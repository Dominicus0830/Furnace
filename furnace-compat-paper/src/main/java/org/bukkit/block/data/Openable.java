package org.bukkit.block.data;

/** 열리는 블록. */
public interface Openable extends BlockData {
    default boolean isOpen() { return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("open"); }
    default void setOpen(boolean value) { ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("open", value); }
}
