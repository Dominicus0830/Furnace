package io.papermc.paper.inventory.recipe;

import it.unimi.dsi.fastutil.ints.Int2IntArrayMap;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntComparators;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenCustomHashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;

/**
 * Paper StackedContentsExtraMap(바이트코드 그대로): 정확히 맞춰야 하는 재료(exact choice)에 아이템 종류 번호 밖의 번호를 붙여
 * 제작 책 채우기가 그 재료를 따로 센다.
 */
public final class StackedContentsExtraMap {

    private final AtomicInteger idCounter = new AtomicInteger(BuiltInRegistries.ITEM.size());
    public final Object2IntMap<ItemStack> exactChoiceIds = new Object2IntOpenCustomHashMap<>(ItemStackLinkedSet.TYPE_AND_TAG);
    private final Int2ObjectMap<ItemStack> idToExactChoice = new Int2ObjectOpenHashMap<>();
    private final StackedContents contents;
    public final Map<Ingredient, IntList> extraStackingIds = new IdentityHashMap<>();
    public Int2IntMap regularRemoved = new Int2IntArrayMap();

    public StackedContentsExtraMap(StackedContents contents, Recipe<?> recipe) {
        this.exactChoiceIds.defaultReturnValue(-1);
        this.contents = contents;
        this.initialize(recipe);
    }

    private void initialize(Recipe<?> recipe) {
        if (recipe.hasExactIngredients()) {
            for (Ingredient ingredient : recipe.getIngredients()) {
                if (!ingredient.isEmpty() && ingredient.exact) {
                    ItemStack[] items = ingredient.getItems();
                    IntList stackingIds = new IntArrayList(items.length);
                    for (ItemStack item : items) {
                        stackingIds.add(this.registerExact(item));
                        if (item.getComponentsPatch().isEmpty()) {
                            stackingIds.add(StackedContents.getStackingIndex(item));
                        }
                    }
                    stackingIds.sort(IntComparators.NATURAL_COMPARATOR);
                    this.extraStackingIds.put(ingredient, stackingIds);
                }
            }
        }
    }

    private int registerExact(ItemStack stack) {
        int id = this.exactChoiceIds.getInt(stack);
        if (id > -1) {
            return id;
        }
        id = this.idCounter.getAndIncrement();
        this.exactChoiceIds.put(stack, id);
        this.idToExactChoice.put(id, stack);
        return id;
    }

    public ItemStack getById(int id) {
        return this.idToExactChoice.get(id);
    }

    public void accountInput(CraftingInput input) {
        for (ItemStack item : input.items()) {
            if (!item.isEmpty() && this.accountStack(item, 1)) {
                int stackingIndex = StackedContents.getStackingIndex(item);
                if (this.contents.take(stackingIndex, 1) == stackingIndex) {
                    this.regularRemoved.put(stackingIndex, 1);
                }
            }
        }
    }

    public void resetExtras() {
        for (int id : this.exactChoiceIds.values()) {
            this.contents.contents.remove(id);
        }
        for (Int2IntMap.Entry entry : this.regularRemoved.int2IntEntrySet()) {
            this.contents.put(entry.getIntKey(), entry.getIntValue());
        }
    }

    public boolean accountStack(ItemStack stack, int count) {
        if (!this.exactChoiceIds.isEmpty()) {
            int id = this.exactChoiceIds.getInt(stack);
            if (id >= 0) {
                this.contents.put(id, count);
                return true;
            }
        }
        return false;
    }
}
