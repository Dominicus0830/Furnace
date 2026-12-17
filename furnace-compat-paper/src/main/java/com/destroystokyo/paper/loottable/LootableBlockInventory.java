package com.destroystokyo.paper.loottable;

/** Paper 1.21.1 LootableBlockInventory: 전리품을 만드는 블록 인벤토리(요새·폐광 상자 등). */
public interface LootableBlockInventory extends LootableInventory {

    /** 전리품 블록. */
    org.bukkit.block.Block getBlock();
}
