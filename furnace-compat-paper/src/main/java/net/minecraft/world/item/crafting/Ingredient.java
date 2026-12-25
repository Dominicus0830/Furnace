package net.minecraft.world.item.crafting;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * 재료(1.21.3 Ingredient — 아이템 묶음 하나: 태그이거나 아이템 목록). 빈 재료는 없다(빈칸은 {@code Optional.empty()}). {@link #test} 는 아이템 종류가 같으면
 * 맞고, Paper 의 정확한 재료({@link #ofStacks})면 컴포넌트까지 본다. 코덱·표시(SlotDisplay)는 바닐라 서버 안에 있어 껍데기로 남는다
 * (부르면 {@code UnsupportedNmsCall}).
 */
public final class Ingredient implements Predicate<ItemStack> {

    private final HolderSet<Item> values;
    private List<Holder<Item>> items;
    /** Paper: null 이 아니면 정확한 재료 — {@link #test} 가 이 스택들과 컴포넌트까지 견준다. */
    private List<ItemStack> itemStacks;

    private Ingredient(HolderSet<Item> values) {
        values.unwrap().ifRight(list -> {
            if (list.isEmpty()) throw new UnsupportedOperationException("Ingredients can't be empty");
            if (list.stream().anyMatch(h -> h.value() == net.minecraft.world.item.Items.AIR)) {
                throw new UnsupportedOperationException("Ingredient can't contain air");
            }
        });
        this.values = values;
    }

    public boolean isExact() { return itemStacks != null; }

    public List<ItemStack> itemStacks() { return itemStacks; }

    public static Ingredient ofStacks(List<ItemStack> stacks) {
        Ingredient ingredient = of(stacks.stream().map(ItemStack::getItem));
        ingredient.itemStacks = stacks;
        return ingredient;
    }

    /** 빈칸(비어 있는 재료)이면 빈 스택만, 아니면 {@link #test}. */
    public static boolean testOptionalIngredient(Optional<Ingredient> ingredient, ItemStack stack) {
        return ingredient.isEmpty() ? stack.isEmpty() : ingredient.get().test(stack);
    }

    public List<Holder<Item>> items() {
        List<Holder<Item>> cached = items;
        if (cached == null) items = cached = com.google.common.collect.ImmutableList.copyOf(values);
        return cached;
    }

    @Override
    public boolean test(ItemStack stack) {
        if (isExact()) {
            for (ItemStack s : itemStacks) if (s.getItem() == stack.getItem() && ItemStack.isSameItemSameComponents(stack, s)) return true;
            return false;
        }
        for (Holder<Item> h : items()) if (stack.is(h)) return true;
        return false;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Ingredient other && Objects.equals(values, other.values) && Objects.equals(itemStacks, other.itemStacks);
    }

    public static Ingredient of(ItemLike item) { return new Ingredient(HolderSet.direct(item.asItem().builtInRegistryHolder())); }

    public static Ingredient of(ItemLike... items) { return of(Arrays.stream(items)); }

    public static Ingredient of(Stream<? extends ItemLike> items) {
        return new Ingredient(HolderSet.direct(items.map(i -> i.asItem().builtInRegistryHolder()).toList()));
    }

    public static Ingredient of(HolderSet<Item> set) { return new Ingredient(set); }
}
