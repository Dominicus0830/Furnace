package org.bukkit.block.data;

/** 열리는 블록. */
public interface Openable extends BlockData {
    default boolean isOpen() { return ((org.domi.furnace.compat.paper.CompatBlockData) this).boolProp("open"); }
    default void setOpen(boolean value) { ((org.domi.furnace.compat.paper.CompatBlockData) this).setBoolProp("open", value); }
}
