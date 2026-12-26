package io.papermc.paper.potion;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.inventory.CraftRecipe;

/** Paper 1.20.1 PaperPotionMix 그대로: 양조 섞기 하나를 NMS 재료로 옮긴 것. */
public record PaperPotionMix(ItemStack result, Ingredient input, Ingredient ingredient) {

    public PaperPotionMix(PotionMix mix) {
        this(CraftItemStack.asNMSCopy(mix.getResult()), CraftRecipe.toIngredient(mix.getInput(), true), CraftRecipe.toIngredient(mix.getIngredient(), true));
    }
}
