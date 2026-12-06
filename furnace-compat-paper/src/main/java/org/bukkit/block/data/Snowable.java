package org.bukkit.block.data;

/** 눈이 덮이는 블록. */
public interface Snowable extends BlockData {
    default boolean isSnowy() { return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("snowy"); }
    default void setSnowy(boolean value) { ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("snowy", value); }
}
