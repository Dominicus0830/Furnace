package io.papermc.paper.inventory.recipe;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenCustomHashSet;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;

/**
 * Paper StackedContentsExtrasMap(1.21.3, 바이트코드 기준): 정확히 맞춰야 하는 재료(exact choice)를 아이템 종류와 따로 세어 제작 책 채우기가 그 스택만 쓰게 한다.
 */
public final class StackedContentsExtrasMap {

    private final StackedContents<ItemOrExact> contents;
    public Object2IntMap<ItemOrExact.Item> regularRemoved = new Object2IntOpenHashMap<>();
    public final ObjectSet<ItemStack> exactIngredients = new ObjectOpenCustomHashSet<>(ItemStackLinkedSet.TYPE_AND_TAG);

    public StackedContentsExtrasMap(StackedContents<ItemOrExact> contents) { this.contents = contents; }

    public void initialize(Recipe<?> recipe) {
        exactIngredients.clear();
        for (var info : recipe.placementInfo().unpackedIngredients()) {
            if (info.isExact()) exactIngredients.addAll(info.allowedItems().stream().map(i -> ((ItemOrExact.Exact) i).stack()).toList());
        }
    }

    public void accountInput(CraftingInput input) {
        for (ItemStack stack : input.items()) {
            if (stack.isEmpty() || !accountStack(stack, 1)) continue;
            // 같은 스택을 종류로도 세었으면 뺀다(resetExtras 가 되돌린다)
            var item = new ItemOrExact.Item(stack);
            if (contents.amounts.containsKey(item)) regularRemoved.put(item, contents.amounts.removeInt(item));
        }
    }

    public void resetExtras() {
        for (ItemStack stack : exactIngredients) contents.amounts.removeInt(new ItemOrExact.Exact(stack));
        for (var e : regularRemoved.object2IntEntrySet()) contents.amounts.addTo(e.getKey(), e.getIntValue());
        exactIngredients.clear();
        regularRemoved.clear();
    }

    public boolean accountStack(ItemStack stack, int count) {
        if (!exactIngredients.contains(stack)) return false;
        contents.account(new ItemOrExact.Exact(stack), count);
        return true;
    }
}
