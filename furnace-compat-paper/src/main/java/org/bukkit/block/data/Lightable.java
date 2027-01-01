package org.bukkit.block.data;

/** 불이 켜지는 블록. */
public interface Lightable extends BlockData {
    default boolean isLit() { return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("lit"); }
    default void setLit(boolean value) { ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("lit", value); }
}
