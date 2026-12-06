package org.bukkit.block.data;

/** 물에 잠기는 블록. */
public interface Waterlogged extends BlockData {
    default boolean isWaterlogged() { return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("waterlogged"); }
    default void setWaterlogged(boolean value) { ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("waterlogged", value); }
}
