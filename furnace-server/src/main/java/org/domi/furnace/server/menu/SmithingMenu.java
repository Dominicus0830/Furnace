// 바닐라 SmithingMenu(대장장이 작업대, smithing) — 칸: 0 거푸집, 1 밑감, 2 재료, 3 결과, 4..30 주 인벤토리, 31..39 핫바.
package org.domi.furnace.server.menu;

import java.util.List;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.recipe.RecipeManager;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.inventory.SmithingMenu")
public class SmithingMenu extends ItemCombinerMenu {

    public static final int TEMPLATE_SLOT = 0, BASE_SLOT = 1, ADDITIONAL_SLOT = 2, RESULT_SLOT = 3;

    /** 세 칸이 다 찼는데 결과가 없으면 1(클라이언트가 화살표에 가위표를 그린다). */
    private final DataSlot hasRecipeError = DataSlot.standalone();

    public SmithingMenu(int containerId, Container playerInventory, MenuPlayer player, int[] blockPos, BlockAccess access) {
        super("minecraft:smithing", containerId, playerInventory, player, blockPos, access, 3);
        addDataSlot(hasRecipeError).set(0);
    }

    @Override protected boolean mayPlaceInput(int index, ItemStack stack) {
        RecipeManager rm = player.recipes();
        return rm != null && rm.smithingAccepts(index, stack);
    }

    @Override protected boolean isValidBlock() { return access.stillBlock(); }

    /** 바닐라는 대장장이 작업대만 결과 칸을 한꺼번에 집기에서 뺀다(모루는 모인다). */
    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) { return slot.container != resultSlots && super.canTakeItemForPickAll(stack, slot); }

    @Override public void onTake(MenuPlayer p, ItemStack stack) {
        p.onItemCrafted(stack, stack.count());
        if (recipeUsed != null) {
            p.triggerRecipeCrafted(recipeUsed, List.of(inputSlots.get(0), inputSlots.get(1), inputSlots.get(2)));
            p.awardRecipes(List.of(recipeUsed));
            recipeUsed = null;
        }
        for (int i = 0; i < 3; i++) shrinkStackInSlot(i);
        access.levelEvent(1044);
    }

    private void shrinkStackInSlot(int i) {
        ItemStack s = inputSlots.get(i);
        if (!s.isEmpty()) inputSlots.set(i, s.withCount(s.count() - 1));
    }

    @Override
    public void createResult() {
        RecipeManager rm = player.recipes();
        ItemStack t = inputSlots.get(0), b = inputSlots.get(1), a = inputSlots.get(2);
        var found = rm == null ? List.<RecipeManager.SmithingEntry>of() : rm.findSmithing(t, b, a);
        if (found.isEmpty()) {
            recipeUsed = null;
            resultSlots.set(0, ItemStack.EMPTY);
        } else {
            var e = found.get(0);
            ItemStack out = e.recipe().assemble(t, b, a, rm.context(), rm.trims());
            recipeUsed = e.id();
            resultSlots.set(0, out);
        }
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        boolean error = getSlot(0).hasItem() && getSlot(1).hasItem() && getSlot(2).hasItem() && !getSlot(RESULT_SLOT).hasItem();
        hasRecipeError.set(error ? 1 : 0);
        firePrepareResult(player, getSlot(RESULT_SLOT));
    }

    public boolean hasRecipeError() { return hasRecipeError.get() > 0; }

    @Override public boolean canMoveIntoInputSlots(ItemStack stack) {
        for (int i = 0; i < 3; i++) if (mayPlaceInput(i, stack) && !getSlot(i).hasItem()) return true;
        return false;
    }
}
