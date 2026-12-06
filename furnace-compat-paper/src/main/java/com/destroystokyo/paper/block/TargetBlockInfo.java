package com.destroystokyo.paper.block;

import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

/** Paper TargetBlockInfo: 바라본 블록과 맞은 면. */
public class TargetBlockInfo {

    private final Block block;
    private final BlockFace blockFace;

    public TargetBlockInfo(Block block, BlockFace blockFace) {
        this.block = block;
        this.blockFace = blockFace;
    }

    public Block getBlock() { return block; }

    public BlockFace getBlockFace() { return blockFace; }

    /** 맞은 면 쪽 이웃 블록(블록을 놓을 자리). */
    public Block getRelativeBlock() { return block.getRelative(blockFace); }

    /** Paper: 광선이 유체를 맞힐지. */
    public enum FluidMode {
        NEVER(org.bukkit.FluidCollisionMode.NEVER),
        SOURCE_ONLY(org.bukkit.FluidCollisionMode.SOURCE_ONLY),
        ALWAYS(org.bukkit.FluidCollisionMode.ALWAYS);

        public final org.bukkit.FluidCollisionMode bukkit;

        FluidMode(org.bukkit.FluidCollisionMode bukkit) { this.bukkit = bukkit; }
    }
}
