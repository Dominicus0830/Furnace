package com.destroystokyo.paper.loottable;

/** Paper PaperLootableBlockInventory: 블록 용기의 기록은 블록 상태 사본(Paper 도 getSnapshot().lootableData()) — update() 로 블록에 쓴다. */
public interface PaperLootableBlockInventory extends LootableBlockInventory, PaperLootableInventory, PaperLootableBlock {

    @Override
    default org.domi.furnace.compat.paper.CompatLoot.Data furnaceLootData() {
        return org.domi.furnace.compat.paper.CompatLoot.blockData((org.bukkit.craftbukkit.block.CraftBlockEntityState) this);
    }
}
