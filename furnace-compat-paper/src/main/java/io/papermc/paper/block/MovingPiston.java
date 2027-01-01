package io.papermc.paper.block;

/** Paper 1.21.1 MovingPiston. */
public interface MovingPiston extends org.bukkit.block.TileState {

    @org.jetbrains.annotations.NotNull
    org.bukkit.block.data.BlockData getMovingBlock();

    @org.jetbrains.annotations.NotNull
    org.bukkit.block.BlockFace getDirection();

    boolean isExtending();

    boolean isPistonHead();
}
