package org.bukkit.craftbukkit.inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.bukkit.Material;
import org.bukkit.inventory.ItemCraftResult;
import org.bukkit.inventory.ItemStack;

/** Server.craftItemResult 의 결과(Paper 와 같은 이름·공개 final). 결과 칸 9개는 공기로 채워 두고 setResultMatrix 로 채운다. */
public final class CraftItemCraftResult implements ItemCraftResult {
    private final ItemStack result;
    private final ItemStack[] resultMatrix;
    private final List<ItemStack> overflowItems;

    public CraftItemCraftResult(ItemStack result) {
        this.result = Objects.requireNonNullElseGet(result, () -> new ItemStack(Material.AIR));
        this.resultMatrix = new ItemStack[9];
        this.overflowItems = new ArrayList<>();
        for (int i = 0; i < this.resultMatrix.length; i++) this.resultMatrix[i] = new ItemStack(Material.AIR);
    }

    @Override
    public ItemStack getResult() { return result; }

    @Override
    public ItemStack[] getResultingMatrix() { return resultMatrix; }

    @Override
    public List<ItemStack> getOverflowItems() { return overflowItems; }

    public void setResultMatrix(int index, ItemStack item) {
        this.resultMatrix[index] = Objects.requireNonNullElseGet(item, () -> new ItemStack(Material.AIR));
    }
}
