package org.bukkit.block.data;

/** 붙는(attached) 속성이 있는 블록(철사 갈고리·철사). */
public interface Attachable extends BlockData {
    default boolean isAttached() { return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("attached"); }
    default void setAttached(boolean attached) { ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("attached", attached); }
}
