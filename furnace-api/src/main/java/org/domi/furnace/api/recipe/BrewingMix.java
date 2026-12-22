// 양조대 레시피 하나(Paper PotionMix): 병 칸 조건 + 재료 칸 조건 → 결과.
package org.domi.furnace.api.recipe;

import java.util.Objects;
import java.util.function.Predicate;
import org.domi.furnace.api.item.ItemStack;

/**
 * 조건은 양조대를 가진 region 스레드에서 불린다 — 빠르고 부작용 없게 쓴다. 결과는 병 칸마다 그대로 들어간다.
 * 나중에 등록한 레시피가 먼저 맞춰지고, 바닐라 레시피보다도 먼저다(Paper 와 같다).
 */
public record BrewingMix(Predicate<ItemStack> input, Predicate<ItemStack> ingredient, ItemStack result) {

    public BrewingMix {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(ingredient, "ingredient");
        Objects.requireNonNull(result, "result");
        if (result.isEmpty()) throw new IllegalArgumentException("result is empty");
    }

    /** 종류만 보는 레시피: 병 칸이 {@code inputItem}, 재료가 {@code ingredientItem}(예: "minecraft:potion", "minecraft:diamond")이면 {@code result}. */
    public static BrewingMix of(String inputItem, String ingredientItem, ItemStack result) {
        String in = key(inputItem), ing = key(ingredientItem);
        return new BrewingMix(s -> s.type().equals(in), s -> s.type().equals(ing), result);
    }

    private static String key(String item) { return item.indexOf(':') < 0 ? "minecraft:" + item : item; }
}
