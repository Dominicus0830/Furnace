package org.bukkit.block.data;

/** 불이 켜지는 블록. */
public interface Lightable extends BlockData {
    default boolean isLit() { return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("lit"); }
    default void setLit(boolean value) { ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("lit", value); }
}
