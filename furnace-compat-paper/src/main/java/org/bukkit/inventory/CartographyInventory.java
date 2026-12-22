package org.bukkit.inventory;

/** 지도 제작대 창: 0 지도, 1 재료, 2 결과. */
public interface CartographyInventory extends Inventory {

    default ItemStack getResult() { return getItem(2); }

    default void setResult(ItemStack newResult) { setItem(2, newResult); }
}
