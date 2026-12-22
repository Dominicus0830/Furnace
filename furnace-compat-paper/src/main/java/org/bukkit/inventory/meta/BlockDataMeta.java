package org.bukkit.inventory.meta;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

/** 아이템에 담긴 블록 상태(minecraft:block_state) — 놓을 때 적용된다. */
public interface BlockDataMeta extends ItemMeta {

    boolean hasBlockData();

    BlockData getBlockData(Material material);

    void setBlockData(BlockData blockData);
}
