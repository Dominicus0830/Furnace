package org.bukkit.inventory.meta;

import org.bukkit.block.BlockState;

/** Paper 1.21.1 BlockStateMeta: 블록 상태(블록 엔티티 내용)를 든 아이템의 메타. 지금은 방패(현수막 상태)만 이 메타를 준다. */
public interface BlockStateMeta extends ItemMeta {

    /** 담긴 블록 상태가 있는가. */
    boolean hasBlockState();

    /** 담긴 블록 상태를 지운다(Paper). */
    void clearBlockState();

    /** 담긴 상태의 사본(없으면 그 종류의 새 상태). 고친 뒤 {@link #setBlockState} 로 돌려놓아야 반영된다. */
    BlockState getBlockState();

    /** 상태를 메타에 옮겨 담는다. 이 아이템에 맞지 않는 상태면 IllegalArgumentException. */
    void setBlockState(BlockState blockState);
}
