package net.minecraft.world.item.crafting;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * 재료(바닐라 1.20.1 Ingredient — 값 목록 {@link Value}: 아이템 하나 또는 태그). {@link #test} 는 바닐라와 같다: 비었으면 빈 스택만, 아니면 아이템 종류가 같으면
 * 맞다(Paper 의 {@link #exact} 면 태그까지). 코덱·스트림 코덱은 바닐라 서버 안에 있어 껍데기로 남는다(부르면 {@code UnsupportedNmsCall}).
 */
public final class Ingredient implements Predicate<ItemStack> {

    public static final Ingredient EMPTY = new Ingredient(Stream.empty());

    private final Value[] values;
    public ItemStack[] itemStacks;
    /** Paper {@code getStackingIds} 가 처음 부를 때 채우는 쌓기 번호 캐시(몸통 복사가 그대로 쓴다). */
    private it.unimi.dsi.fastutil.ints.IntList stackingIds;
    /** Paper: 참이면 {@link #test} 가 태그까지 본다(CraftBukkit 의 정확한 재료). */
    public boolean exact;

    public Ingredient(Stream<? extends Value> values) { this.values = values.toArray(Value[]::new); }

    private Ingredient(Value[] values) { this.values = values; }

    public ItemStack[] getItems() {
        ItemStack[] cached = itemStacks;
        if (cached == null) {
            cached = Arrays.stream(values).flatMap(v -> v.getItems().stream()).distinct().toArray(ItemStack[]::new);
            itemStacks = cached;
        }
        return cached;
    }

    @Override
    public boolean test(ItemStack stack) {
        if (stack == null) return false;
        if (isEmpty()) return stack.isEmpty();
        for (ItemStack s : getItems()) {
            if (exact) {
                if (s.getItem() == stack.getItem() && ItemStack.isSameItemSameTags(stack, s)) return true;
            } else if (s.is(stack.getItem())) {
                return true;
            }
        }
        return false;
    }

    public boolean isEmpty() { return values.length == 0; }

    private static Ingredient fromValues(Stream<? extends Value> values) {
        Ingredient ingredient = new Ingredient(values);
        return ingredient.isEmpty() ? EMPTY : ingredient;
    }

    public static Ingredient of() { return EMPTY; }

    public static Ingredient of(ItemLike... items) { return of(Arrays.stream(items).map(ItemStack::new)); }

    public static Ingredient of(ItemStack... stacks) { return of(Arrays.stream(stacks)); }

    public static Ingredient of(Stream<ItemStack> stacks) { return fromValues(stacks.filter(s -> !s.isEmpty()).map(ItemValue::new)); }

    public static Ingredient of(TagKey<Item> tag) { return fromValues(Stream.of(new TagValue(tag))); }

    /** 재료 값 하나가 내는 스택들. */
    public interface Value {
        Collection<ItemStack> getItems();

        com.google.gson.JsonObject serialize();
    }

    /** 아이템 하나(스택). */
    public static class ItemValue implements Value {

        private final ItemStack item;

        public ItemValue(ItemStack item) { this.item = item; }

        @Override
        public Collection<ItemStack> getItems() { return Collections.singleton(item); }

        @Override
        public com.google.gson.JsonObject serialize() {
            com.google.gson.JsonObject o = new com.google.gson.JsonObject();
            o.addProperty("item", BuiltInRegistries.ITEM.getKey(item.getItem()).toString());
            return o;
        }
    }

    /** 태그 하나. */
    static class TagValue implements Value {

        private final TagKey<Item> tag;

        TagValue(TagKey<Item> tag) { this.tag = tag; }

        @Override
        public Collection<ItemStack> getItems() {
            List<ItemStack> out = new java.util.ArrayList<>();
            for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) out.add(new ItemStack(holder.value()));
            return out;
        }

        @Override
        public com.google.gson.JsonObject serialize() {
            com.google.gson.JsonObject o = new com.google.gson.JsonObject();
            o.addProperty("tag", tag.location().toString());
            return o;
        }
    }
}
