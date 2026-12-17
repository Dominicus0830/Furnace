package io.papermc.paper.potion;

import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.craftbukkit.inventory.CraftRecipe;
import org.bukkit.inventory.RecipeChoice;

/** Paper PaperPotionMix(바이트코드 그대로): 양조 섞기 하나를 NMS 아이템 조건으로 옮긴 것. */
public record PaperPotionMix(ItemStack result, Predicate<ItemStack> input, Predicate<ItemStack> ingredient) {

    public PaperPotionMix(PotionMix mix) {
        this(CraftItemStack.asNMSCopy(mix.getResult()), convert(mix.getInput()), convert(mix.getIngredient()));
    }

    static Predicate<ItemStack> convert(RecipeChoice choice) {
        if (choice instanceof PredicateRecipeChoice predicateChoice) {
            return stack -> predicateChoice.test(CraftItemStack.asBukkitCopy(stack));
        }
        return CraftRecipe.toIngredient(choice, true);
    }
}
