package org.bukkit.craftbukkit.inventory;

import java.util.List;
import org.bukkit.inventory.ItemCraftResult;
import org.bukkit.inventory.ItemStack;

/** Server.craftItemResult 의 결과(Paper 와 같은 이름·공개 final). */
public final class CraftItemCraftResult implements ItemCraftResult {
    private final ItemStack result;
    private final ItemStack[] resultingMatrix;
    private final List<ItemStack> overflowItems;

    public CraftItemCraftResult(ItemStack result, ItemStack[] resultingMatrix, List<ItemStack> overflowItems) {
        this.result = result;
        this.resultingMatrix = resultingMatrix;
        this.overflowItems = overflowItems;
    }

    @Override
    public ItemStack getResult() { return result; }

    @Override
    public ItemStack[] getResultingMatrix() { return resultingMatrix; }

    @Override
    public List<ItemStack> getOverflowItems() { return overflowItems; }
}
