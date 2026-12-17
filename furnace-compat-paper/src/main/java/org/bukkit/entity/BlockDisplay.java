package org.bukkit.entity;


/** Paper 1.21.1 BlockDisplay. */
public interface BlockDisplay extends Display {

    /** Gets the block displayed. */
    @org.jetbrains.annotations.NotNull
    org.bukkit.block.data.BlockData getBlock();

    void setBlock(@org.jetbrains.annotations.NotNull org.bukkit.block.data.BlockData block);
}
