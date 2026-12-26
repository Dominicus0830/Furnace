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

    /** Paper: 없거나 빈 선택이면 빈칸({@code Optional.empty()}). */
    default java.util.Optional<Ingredient> toNMSOptional(RecipeChoice bukkit, boolean requireNotEmpty) {
        return bukkit == null || bukkit == RecipeChoice.empty() ? java.util.Optional.empty() : java.util.Optional.of(toNMS(bukkit, requireNotEmpty));
    }

    default Ingredient toNMS(RecipeChoice bukkit, boolean requireNotEmpty) {
        return toIngredient(bukkit, requireNotEmpty);
    }

    /** Paper: RecipeChoice → NMS 재료. 빈 재료는 만들 수 없고, ExactChoice 는 컴포넌트까지 보는 재료다. */
    static Ingredient toIngredient(RecipeChoice bukkit, boolean requireNotEmpty) {
        Ingredient stack;
        if (bukkit == null) {
            stack = Ingredient.of();
        } else if (bukkit instanceof RecipeChoice.MaterialChoice choice) {
            stack = Ingredient.of(choice.getChoices().stream().map(CraftItemType::bukkitToMinecraft));
        } else if (bukkit instanceof RecipeChoice.ExactChoice choice) {
            stack = Ingredient.ofStacks(choice.getChoices().stream().map(CraftItemStack::asNMSCopy).toList());
        } else if (bukkit == RecipeChoice.empty()) {
            throw new IllegalArgumentException("This ingredient cannot be empty");
        } else {
            throw new IllegalArgumentException("Unknown recipe stack instance " + bukkit);
        }
        var items = stack.items().toList();
        if (requireNotEmpty) {
            Preconditions.checkArgument(!items.isEmpty(), "Recipe requires at least one non-air choice");
        }
        return stack;
    }

    static RecipeChoice toBukkit(java.util.Optional<Ingredient> list) {
        return list.<RecipeChoice>map(CraftRecipe::toBukkit).orElse(RecipeChoice.empty());
    }

    /** Paper: NMS 재료 → RecipeChoice(정확한 재료는 ExactChoice, 아니면 MaterialChoice). */
    static RecipeChoice toBukkit(Ingredient list) {
        var items = list.items().toList();
        if (items.isEmpty()) return RecipeChoice.empty();
        if (list.isExact()) {
            List<org.bukkit.inventory.ItemStack> choices = new ArrayList<>(list.itemStacks().size());
            for (net.minecraft.world.item.ItemStack i : list.itemStacks()) choices.add(CraftItemStack.asBukkitCopy(i));
            return new RecipeChoice.ExactChoice(choices);
        }
        List<Material> choices = new ArrayList<>(items.size());
        for (var i : items) choices.add(CraftItemType.minecraftToBukkit(i.value()));
        return new RecipeChoice.MaterialChoice(choices);
    }

    static net.minecraft.resources.ResourceKey<net.minecraft.world.item.crafting.Recipe<?>> toMinecraft(org.bukkit.NamespacedKey key) {
        return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
                org.bukkit.craftbukkit.util.CraftNamespacedKey.toMinecraft(key));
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
