package com.destroystokyo.paper.loottable;

import org.bukkit.loot.LootTable;
import org.bukkit.loot.Lootable;

/** Paper PaperLootable: 표·씨앗 한쪽만 바꾸는 것은 둘을 함께 바꾸는 setLootTable(table, seed) 로. */
public interface PaperLootable extends Lootable {

    @Override
    default void setLootTable(final LootTable table) { this.setLootTable(table, this.getSeed()); }

    @Override
    default void setSeed(final long seed) { this.setLootTable(this.getLootTable(), seed); }
}
