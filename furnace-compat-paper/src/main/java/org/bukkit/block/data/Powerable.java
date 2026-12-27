package org.bukkit.block.data;

/** 신호를 받는 블록. */
public interface Powerable extends BlockData {
    default boolean isPowered() { return ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).boolProp("powered"); }
    default void setPowered(boolean value) { ((org.bukkit.craftbukkit.block.data.CraftBlockData) this).setBoolProp("powered", value); }
}
