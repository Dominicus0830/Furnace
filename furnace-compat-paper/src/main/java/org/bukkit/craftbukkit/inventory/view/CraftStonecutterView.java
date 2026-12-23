package org.bukkit.craftbukkit.inventory.view;

import org.bukkit.craftbukkit.inventory.CraftInventoryView;
import org.bukkit.entity.HumanEntity;
import org.domi.furnace.compat.nms.NmsMenuCalls;

/** StonecutterMenu 의 창(Paper 와 같은 이름): 값은 창의 Paper 몸통이 읽고 쓴다. 플러그인이 만든 창의 {@code getBukkitView()} 가 만든다. */
public class CraftStonecutterView extends CraftInventoryView implements org.bukkit.inventory.view.StonecutterView {

    public CraftStonecutterView(HumanEntity player, org.bukkit.inventory.StonecutterInventory viewing, net.minecraft.world.inventory.StonecutterMenu container) {
        super(player, viewing, container);
    }

    @Override
    public org.bukkit.inventory.StonecutterInventory getTopInventory() { return (org.bukkit.inventory.StonecutterInventory) super.getTopInventory(); }

    @Override
    public int getSelectedRecipeIndex() { return NmsMenuCalls.data(getHandle(), 0, "getSelectedRecipeIndex"); }

    @Override
    public java.util.List<org.bukkit.inventory.StonecuttingRecipe> getRecipes() {
        var out = new java.util.ArrayList<org.bukkit.inventory.StonecuttingRecipe>();
        for (Object holder : (java.util.List<?>) NmsMenuCalls.call(getHandle(), "getRecipes")) out.add((org.bukkit.inventory.StonecuttingRecipe) NmsMenuCalls.call(holder, "toBukkitRecipe"));
        return out;
    }

    @Override
    public int getRecipeAmount() { return (int) NmsMenuCalls.call(getHandle(), "getNumRecipes"); }
}
