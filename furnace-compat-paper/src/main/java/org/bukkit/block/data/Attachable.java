package org.bukkit.block.data;

/** 붙는(attached) 속성이 있는 블록(철사 갈고리·철사). */
public interface Attachable extends BlockData {
    default boolean isAttached() { return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("attached"); }
    default void setAttached(boolean attached) { ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("attached", attached); }
}
