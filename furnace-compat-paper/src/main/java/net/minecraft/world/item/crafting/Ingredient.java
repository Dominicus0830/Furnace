package net.minecraft.world.item.crafting;

import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenCustomHashSet;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * 재료(1.21.4 Ingredient — 아이템 묶음 하나: 태그이거나 아이템 목록). 빈 재료는 없다(빈칸은 {@code Optional.empty()}). {@link #test} 는 아이템 종류가 같으면
 * 맞고, Paper 의 정확한 재료({@link #ofStacks})면 컴포넌트까지 본다. 코덱·표시(SlotDisplay)는 바닐라 서버 안에 있어 껍데기로 남는다
 * (부르면 {@code UnsupportedNmsCall}).
 */
public final class Ingredient implements net.minecraft.world.entity.player.StackedContents.IngredientInfo<io.papermc.paper.inventory.recipe.ItemOrExact>,
        Predicate<ItemStack> {

    private final HolderSet<Item> values;
    /** Paper: null 이 아니면 정확한 재료 — {@link #test} 가 이 스택들과 컴포넌트까지 견준다. */
    private Set<ItemStack> itemStacks;

    /** Paper {@code ItemStackLinkedSet.createTypeAndComponentsSet}: 종류와 컴포넌트가 같은 스택은 하나(개수는 보지 않는다). */
    private static final Hash.Strategy<ItemStack> TYPE_AND_COMPONENTS = new Hash.Strategy<>() {
        @Override
        public int hashCode(ItemStack stack) { return ItemStack.hashItemAndComponents(stack); }

        @Override
        public boolean equals(ItemStack a, ItemStack b) {
            return a == b || a != null && b != null && a.isEmpty() == b.isEmpty() && ItemStack.isSameItemSameComponents(a, b);
        }
    };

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

    public Set<ItemStack> itemStacks() { return itemStacks; }

    public static Ingredient ofStacks(List<ItemStack> stacks) {
        Ingredient ingredient = of(stacks.stream().map(ItemStack::getItem));
        Set<ItemStack> set = new ObjectLinkedOpenCustomHashSet<>(TYPE_AND_COMPONENTS);
        set.addAll(stacks);
        ingredient.itemStacks = Collections.unmodifiableSet(set);
        return ingredient;
    }

    /** 빈칸(비어 있는 재료)이면 빈 스택만, 아니면 {@link #test}. */
    public static boolean testOptionalIngredient(Optional<Ingredient> ingredient, ItemStack stack) {
        return ingredient.isEmpty() ? stack.isEmpty() : ingredient.get().test(stack);
    }

    public Stream<Holder<Item>> items() { return values.stream(); }

    public boolean isEmpty() { return values.size() == 0; }

    @Override
    public boolean test(ItemStack stack) {
        if (isExact()) return itemStacks.contains(stack);
        return stack.is(values);
    }

    /** 제작 책 채우기: 종류 단위는 정확하지 않은 재료만, 스택 단위는 정확한 재료만 받는다. */
    @Override
    public boolean acceptsItem(io.papermc.paper.inventory.recipe.ItemOrExact item) {
        return switch (item) {
            case io.papermc.paper.inventory.recipe.ItemOrExact.Item i -> !isExact() && values.contains(i.item());
            case io.papermc.paper.inventory.recipe.ItemOrExact.Exact e -> isExact() && itemStacks.contains(e.stack());
        };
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
