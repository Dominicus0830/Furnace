package io.papermc.paper.potion;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.inventory.CraftRecipe;
import org.bukkit.inventory.RecipeChoice;

/** Paper PaperPotionMix(바이트코드 그대로): 양조 섞기 하나를 NMS 아이템 조건으로 옮긴 것. */
public record PaperPotionMix(ItemStack result, Ingredient input, Ingredient ingredient) {

    public PaperPotionMix(PotionMix mix) {
        this(CraftItemStack.asNMSCopy(mix.getResult()), convert(mix.getInput()), convert(mix.getIngredient()));
    }

    static Ingredient convert(RecipeChoice choice) {
        return CraftRecipe.toIngredient(choice, true);
    }
}
