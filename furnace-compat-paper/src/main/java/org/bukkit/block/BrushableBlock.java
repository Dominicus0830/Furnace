package org.bukkit.block;

/** Paper 1.21.1 BrushableBlock: 솔질할 수 있는 블록(수상한 모래·자갈)의 보관 아이템. */
public interface BrushableBlock extends org.bukkit.loot.Lootable, TileState {

    /** Paper: 안에 든 아이템 사본(비면 AIR 스택). */
    @org.jetbrains.annotations.NotNull org.bukkit.inventory.ItemStack getItem();

    /** Paper: 안에 든 아이템을 바꾼다(null 이면 비움). 스냅샷에만 적히고 update 때 반영된다. */
    void setItem(@org.jetbrains.annotations.Nullable org.bukkit.inventory.ItemStack item);
}
