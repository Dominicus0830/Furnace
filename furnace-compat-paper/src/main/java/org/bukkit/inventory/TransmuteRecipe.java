package org.bukkit.inventory;

import com.google.common.base.Preconditions;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.NotNull;

/** Paper API: 아이템 바꾸기 제작법(1.21.2~). input 아이템의 구성 요소를 지닌 채 종류만 result 로 바뀐다. */
public class TransmuteRecipe extends CraftingRecipe implements ComplexRecipe {

    private final RecipeChoice input;
    private final RecipeChoice material;

    public TransmuteRecipe(@NotNull NamespacedKey key, @NotNull Material result, @NotNull RecipeChoice input, @NotNull RecipeChoice material) {
        super(key, checkResult(result));
        this.input = input.validate(false).clone();
        this.material = material.validate(false).clone();
    }

    private static ItemStack checkResult(Material result) {
        Preconditions.checkArgument(result != null && !result.isAir(), "Recipe result must be a non-air item");
        return new ItemStack(result);
    }

    /** 구성 요소를 넘겨 주는 재료. */
    @NotNull
    public RecipeChoice getInput() {
        return this.input.clone();
    }

    /** 함께 넣는 재료. */
    @NotNull
    public RecipeChoice getMaterial() {
        return this.material.clone();
    }
}
