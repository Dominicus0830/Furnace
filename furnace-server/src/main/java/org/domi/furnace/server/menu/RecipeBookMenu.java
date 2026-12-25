// 바닐라 RecipeBookMenu: 레시피 북이 격자를 채울 수 있는 메뉴(인벤토리 2×2 · 제작대 3×3 · 화로류 1×1).
package org.domi.furnace.server.menu;

import org.domi.furnace.server.recipe.RecipeManager.CraftingEntry;
import org.domi.furnace.server.recipe.StackedContents;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.inventory.RecipeBookMenu")
public interface RecipeBookMenu {

    int resultSlotIndex();

    int gridWidth();

    int gridHeight();

    /** 재료 칸(격자 순서, 결과 칸 제외). */
    default int[] gridSlots() {
        int[] out = new int[gridWidth() * gridHeight()];
        for (int i = 0, slot = 0; i < out.length; i++, slot++) {
            if (slot == resultSlotIndex()) slot++;
            out[i] = slot;
        }
        return out;
    }

    /** 다시 채우거나 유령을 띄우기 전에 내용을 인벤토리로 돌려보내는 칸. */
    default int[] slotsToClear() { return gridSlots(); }

    /** 이 창에서 놓을 수 있는 종류의 조합법인가. */
    default boolean accepts(org.domi.furnace.server.recipe.Recipe recipe) { return recipe.isCrafting(); }

    Slot slot(int index);

    int containerId();

    void fillCraftSlotsStackedContents(StackedContents sc);

    /** 격자와 결과 칸을 비운다(알림 없이). */
    void clearCraftingContent();

    /** 지금 격자가 이 레시피에 맞는가. */
    boolean recipeMatches(CraftingEntry recipe);

    default void beginPlacingRecipe() { }

    default void finishPlacingRecipe(CraftingEntry recipe) { }
}
