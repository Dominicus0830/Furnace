package org.bukkit.event.inventory;

import org.bukkit.event.HandlerList;
import org.bukkit.inventory.InventoryView;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.view.AnvilView;

/** 모루가 결과를 정했을 때(재료·이름이 바뀔 때마다). 비용은 {@code getView().setRepairCost(…)}. */
public class PrepareAnvilEvent extends com.destroystokyo.paper.event.inventory.PrepareResultEvent {



    @Override
    public AnvilInventory getInventory() { return (AnvilInventory) super.getInventory(); }

    @Override
    public void setResult(ItemStack result) { super.setResult(result); }



    // Paper - move HandlerList to PrepareInventoryResultEvent

    public PrepareAnvilEvent(@NotNull InventoryView inventory, @Nullable ItemStack result) {
        super(inventory, result);
    }
}
