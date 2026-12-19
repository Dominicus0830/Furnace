package org.bukkit.block;

/** Paper 1.21.1 ShulkerBox. 열기·닫기(Lidded)는 서버 연결 전이라 아직 없다. */
public interface ShulkerBox extends Container, com.destroystokyo.paper.loottable.LootableBlockInventory, Lidded {

    /** Paper: 상자 색(색 없는 shulker_box 는 null). */
    org.bukkit.DyeColor getColor();
}
