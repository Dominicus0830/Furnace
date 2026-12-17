package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.crafting.Ingredient;
import org.bukkit.Material;
import org.bukkit.inventory.RecipeChoice;

/** Bukkit 레시피를 서버 레시피 표에 올릴 수 있는 Craft 레시피(Paper 와 같은 이름·같은 변환 도우미). */
public interface CraftRecipe extends org.bukkit.inventory.Recipe {

    /** 서버 레시피 표에 올린다(소유 플러그인 없이 남는다). 같은 키가 이미 있으면 IllegalStateException("Duplicate recipe ignored with ID …"). */
    void addToCraftingManager();

    default Ingredient toNMS(RecipeChoice bukkit, boolean requireNotEmpty) {
        return toIngredient(bukkit, requireNotEmpty);
    }

    /** Paper: RecipeChoice → NMS 재료. null·empty 는 빈 재료, ExactChoice 는 컴포넌트까지 보는 재료. */
    static Ingredient toIngredient(RecipeChoice bukkit, boolean requireNotEmpty) {
        Ingredient stack;
        if (bukkit == null) {
            stack = Ingredient.EMPTY;
        } else if (bukkit instanceof RecipeChoice.MaterialChoice) {
            stack = new Ingredient(((RecipeChoice.MaterialChoice) bukkit).getChoices().stream()
                    .map(mat -> new Ingredient.ItemValue(CraftItemStack.asNMSCopy(new org.bukkit.inventory.ItemStack(mat)))));
        } else if (bukkit instanceof RecipeChoice.ExactChoice) {
            stack = new Ingredient(((RecipeChoice.ExactChoice) bukkit).getChoices().stream()
                    .map(mat -> new Ingredient.ItemValue(CraftItemStack.asNMSCopy(mat))));
            stack.exact = true;
        } else if (bukkit == RecipeChoice.empty()) {
            stack = Ingredient.EMPTY;
        } else {
            throw new IllegalArgumentException("Unknown recipe stack instance " + bukkit);
        }

        stack.getItems();
        if (requireNotEmpty) {
            Preconditions.checkArgument(stack.itemStacks.length != 0, "Recipe requires at least one non-air choice");
        }
        return stack;
    }

    /** Paper: NMS 재료 → RecipeChoice(빈 재료는 empty, exact 는 ExactChoice, 아니면 MaterialChoice). */
    static RecipeChoice toBukkit(Ingredient list) {
        list.getItems();
        if (list.itemStacks.length == 0) {
            return RecipeChoice.empty();
        }
        if (list.exact) {
            List<org.bukkit.inventory.ItemStack> choices = new ArrayList<>(list.itemStacks.length);
            for (net.minecraft.world.item.ItemStack i : list.itemStacks) {
                choices.add(CraftItemStack.asBukkitCopy(i));
            }
            return new RecipeChoice.ExactChoice(choices);
        }
        List<Material> choices = new ArrayList<>(list.itemStacks.length);
        for (net.minecraft.world.item.ItemStack i : list.itemStacks) {
            choices.add(org.bukkit.craftbukkit.util.CraftMagicNumbers.getMaterial(i.getItem()));
        }
        return new RecipeChoice.MaterialChoice(choices);
    }

    static net.minecraft.world.item.crafting.CraftingBookCategory getCategory(org.bukkit.inventory.recipe.CraftingBookCategory bukkit) {
        return net.minecraft.world.item.crafting.CraftingBookCategory.valueOf(bukkit.name());
    }

    static org.bukkit.inventory.recipe.CraftingBookCategory getCategory(net.minecraft.world.item.crafting.CraftingBookCategory nms) {
        return org.bukkit.inventory.recipe.CraftingBookCategory.valueOf(nms.name());
    }

    static net.minecraft.world.item.crafting.CookingBookCategory getCategory(org.bukkit.inventory.recipe.CookingBookCategory bukkit) {
        return net.minecraft.world.item.crafting.CookingBookCategory.valueOf(bukkit.name());
    }

    static org.bukkit.inventory.recipe.CookingBookCategory getCategory(net.minecraft.world.item.crafting.CookingBookCategory nms) {
        return org.bukkit.inventory.recipe.CookingBookCategory.valueOf(nms.name());
    }
}
