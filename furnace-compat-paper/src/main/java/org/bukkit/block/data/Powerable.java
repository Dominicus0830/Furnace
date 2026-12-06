package org.bukkit.block.data;

/** 신호를 받는 블록. */
public interface Powerable extends BlockData {
    default boolean isPowered() { return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("powered"); }
    default void setPowered(boolean value) { ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("powered", value); }
}
