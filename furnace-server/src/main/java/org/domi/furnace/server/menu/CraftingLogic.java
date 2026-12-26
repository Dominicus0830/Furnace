// 바닐라 CraftingMenu.slotChangedCraftingGrid — 격자가 바뀌면 레시피를 찾아 결과 칸을 채우고, 그 칸을 클라이언트에 바로 보낸다.
package org.domi.furnace.server.menu;

import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.recipe.CraftingInput;
import org.domi.furnace.server.recipe.RecipeManager.CraftingEntry;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.inventory.CraftingMenu")
final class CraftingLogic {

    private CraftingLogic() { }

    /** 지난번에 맞은 레시피가 아직 맞으면 그것을 쓴다(CraftBukkit CraftingContainer.getCurrentRecipe). */
    static void slotChangedCraftingGrid(AbstractContainerMenu menu, MenuPlayer owner, CraftingGrid grid, ResultContainer result) {
        if (owner == null) return;
        var recipes = owner.recipes();
        CraftingInput input = grid.asInput();
        ItemStack out = ItemStack.EMPTY;
        String used = null;
        CraftingEntry current = null;
        if (recipes != null) {
            CraftingEntry e = recipes.findCrafting(input, result.currentRecipe());
            current = e;   // CraftBukkit: container.setCurrentRecipe(maybeRecipe.orElse(null)) — 맞는 것이 없으면 null
            if (e != null && result.setRecipeUsed(owner, e)) {
                // 바닐라는 여기서 isItemEnabled(기능 플래그)도 본다 — 실험 기능 아이템은 아직 없다.
                out = e.recipe().assemble(input, recipes.context());
                used = e.id().toString();
            }
        }
        result.setCurrentRecipe(current);
        out = owner.prepareCraft(menu, used, out);   // 플러그인 PrepareItemCraftEvent
        result.set(0, out);
        menu.setRemoteSlot(0, out);
        menu.sendSlotChange(0, out);
    }
}
