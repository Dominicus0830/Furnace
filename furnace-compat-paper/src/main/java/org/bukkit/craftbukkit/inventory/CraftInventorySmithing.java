package org.bukkit.craftbukkit.inventory;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.domi.furnace.compat.paper.CompatRecipes;

/** 대장장이 작업대(Paper 와 같은 이름): 0 형판, 1 바탕, 2 재료, 3 결과. */
public class CraftInventorySmithing extends CraftResultInventory implements org.bukkit.inventory.SmithingInventory {

    private final org.bukkit.Location location;

    public CraftInventorySmithing(org.domi.furnace.api.inventory.Inventory handle) {
        super(handle, org.bukkit.event.inventory.InventoryType.SMITHING, () -> null);
        this.location = null;
    }

    /** Paper: 플러그인이 만든 NMS 창의 재료 칸과 결과 칸. */
    public CraftInventorySmithing(org.bukkit.Location location, net.minecraft.world.Container inventory, net.minecraft.world.inventory.ResultContainer resultInventory) {
        super(new org.domi.furnace.compat.nms.NmsContainerInventory(inventory, resultInventory), org.bukkit.event.inventory.InventoryType.SMITHING, () -> null);
        this.location = location;
    }

    @Override
    public net.minecraft.world.inventory.ResultContainer getResultInventory() { return (net.minecraft.world.inventory.ResultContainer) super.getResultInventory(); }

    @Override
    public org.bukkit.Location getLocation() { return location != null ? location : super.getLocation(); }

    @Override
    public ItemStack getResult() { return getItem(3); }

    @Override
    public void setResult(ItemStack item) { setItem(3, item); }

    /** Paper: 결과 칸이 기억하는 레시피(플러그인이 바꿨으면 그것). */
    @Override
    public Recipe getRecipe() {
        if (super.getResultInventory() instanceof org.domi.furnace.compat.nms.NmsHandleResultContainer own) return own.furnaceRecipe();
        return org.domi.furnace.compat.nms.NmsRecipeManager.toBukkitOrNull(getResultInventory().getRecipeUsed());
    }

    @Override
    protected Recipe furnaceRecipe() { return CompatRecipes.smithing(getItem(0), getItem(1), getItem(2)); }
}
