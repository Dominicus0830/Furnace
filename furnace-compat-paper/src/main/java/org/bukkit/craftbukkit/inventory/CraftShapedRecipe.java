package org.bukkit.craftbukkit.inventory;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;

public class CraftShapedRecipe extends ShapedRecipe implements CraftRecipe {

    public CraftShapedRecipe(NamespacedKey key, ItemStack result) { super(key, result); }

    /** Paper: NMS 레시피가 만든 Bukkit 보기(ShapedRecipe.toBukkitRecipe) — 원래 NMS 레시피를 쥔다. */
    @SuppressWarnings("unused")
    private net.minecraft.world.item.crafting.ShapedRecipe recipe;

    public CraftShapedRecipe(ItemStack result, net.minecraft.world.item.crafting.ShapedRecipe recipe) {
        this(org.bukkit.craftbukkit.util.CraftNamespacedKey.fromMinecraft(recipe.getId()), result);
        this.recipe = recipe;
    }

    public static CraftShapedRecipe fromBukkitRecipe(ShapedRecipe recipe) {
        if (recipe instanceof CraftShapedRecipe craft) return craft;
        CraftShapedRecipe ret = new CraftShapedRecipe(recipe.getKey(), recipe.getResult());
        ret.setGroup(recipe.getGroup());
        ret.setCategory(recipe.getCategory());
        String[] shape = recipe.getShape();
        ret.shape(shape);
        for (Character c : recipe.getChoiceMap().keySet()) {
            RecipeChoice choice = recipe.getChoiceMap().get(c);
            if (choice != null) ret.setIngredient(c, choice);
        }
        return ret;
    }

    @Override
    public void addToCraftingManager() { org.domi.furnace.compat.paper.CompatRecipes.add(this); }
}
