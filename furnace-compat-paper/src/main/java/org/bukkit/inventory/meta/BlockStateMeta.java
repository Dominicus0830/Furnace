package org.bukkit.inventory.meta;

import org.jetbrains.annotations.NotNull;

import org.bukkit.block.BlockState;

/** 블록 정보를 담은 아이템(셜커 상자·상자·표지판 …). */
public interface BlockStateMeta extends ItemMeta {

    boolean hasBlockState();



    BlockState getBlockState();

    void setBlockState(BlockState blockState);

    @Override
    BlockStateMeta clone();
}
