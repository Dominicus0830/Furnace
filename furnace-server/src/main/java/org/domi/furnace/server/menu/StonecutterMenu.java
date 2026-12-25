// 바닐라 StonecutterMenu(석재 절단기, stonecutter) — 칸: 0 재료, 1 결과, 2..28 주 인벤토리, 29..37 핫바. 데이터 0 = 고른 레시피 번호.
package org.domi.furnace.server.menu;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.recipe.RecipeManager;
import org.domi.furnace.server.recipe.RecipeManager.StonecuttingEntry;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.inventory.StonecutterMenu")
public class StonecutterMenu extends AbstractContainerMenu {

    public static final int INPUT_SLOT = 0, RESULT_SLOT = 1, INV_SLOT_START = 2, INV_SLOT_END = 29, USE_ROW_SLOT_START = 29, USE_ROW_SLOT_END = 38;

    private final int[] blockPos;
    private final BlockAccess access;
    private final MenuPlayer owner;
    private final DataSlot selectedRecipeIndex = DataSlot.standalone();
    private List<StonecuttingEntry> recipes = new ArrayList<>();
    private ItemStack input = ItemStack.EMPTY;
    private long lastSoundTime;
    private ResourceId recipeUsed;
    private final Container inputContainer;
    private final ResultContainer resultContainer = new ResultContainer(new SimpleContainer(1));
    final Slot inputSlot;
    final Slot resultSlot;

    /** Paper {@code registerUpdateListener}: 재료가 바뀔 때마다 부른다(하나만, 새로 달면 갈아 끼운다). */
    private Runnable updateListener;

    public void setUpdateListener(Runnable listener) { this.updateListener = listener; }

    private void fireUpdate() {
        if (updateListener != null) updateListener.run();
    }

    public StonecutterMenu(int containerId, Container playerInventory, MenuPlayer owner, int[] blockPos, BlockAccess access) {
        super("minecraft:stonecutter", containerId);
        this.owner = owner;
        this.blockPos = blockPos;
        this.access = access;
        this.inputContainer = new SimpleContainer(1) {
            @Override public void setChanged() {
                super.setChanged();
                slotsChanged(this);   // 바닐라는 여기서 broadcastChanges 를 하지 않는다(재정의한 slotsChanged 가 결과 목록만 다시 구한다)
                fireUpdate();
            }
        };
        inputSlot = addSlot(new Slot(inputContainer, 0));
        resultSlot = addSlot(new Slot(resultContainer, 0) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }

            @Override public void onTake(MenuPlayer player, ItemStack stack) {
                player.onItemCrafted(stack, stack.count());
                if (recipeUsed != null) {   // resultContainer.awardUsedRecipes(player, [재료]) — 특수 레시피가 아니므로 배운다
                    player.triggerRecipeCrafted(recipeUsed, List.of(inputSlot.getItem()));
                    player.awardRecipes(List.of(recipeUsed));
                    recipeUsed = null;
                }
                ItemStack removed = inputSlot.remove(1);
                if (!removed.isEmpty()) setupResultSlot(selectedRecipeIndex.get());
                long now = access.gameTime();
                if (lastSoundTime != now) {
                    access.playSound("minecraft:ui.stonecutter.take_result");
                    lastSoundTime = now;
                }
                super.onTake(player, stack);
            }
        });
        addStandardInventorySlots(playerInventory);
        addDataSlot(selectedRecipeIndex);   // 바닐라 DataSlot.standalone() 은 0 에서 시작한다
    }

    public List<StonecuttingEntry> recipes() { return recipes; }

    public int selectedRecipeIndex() { return selectedRecipeIndex.get(); }

    /** 고를 수 있는 레시피 이름(차례대로). */
    public List<String> recipeIds() {
        List<String> out = new ArrayList<>(recipes.size());
        for (StonecuttingEntry e : recipes) out.add(e.id().toString());
        return out;
    }

    /** 고를 수 있는 레시피를 이 이름들로 바꾼다(고른 번호·결과 칸은 그대로 — Paper 목록을 직접 고친 것과 같다). 표에 없는 이름이면 false. */
    public boolean setRecipeIds(List<String> ids) {
        RecipeManager rm = owner.recipes();
        List<StonecuttingEntry> next = new ArrayList<>(ids.size());
        for (String id : ids) {
            StonecuttingEntry found = null;
            for (StonecuttingEntry e : recipes) if (e.id().toString().equals(id)) found = e;
            if (found == null && rm != null) found = rm.stonecutting(id);
            if (found == null) return false;
            next.add(found);
        }
        recipes = next;
        return true;
    }

    @Override public int[] containerBlockPos() { return blockPos; }

    @Override public boolean stillValid(MenuPlayer player) {
        if (!checkReachable) return true;   // CraftBukkit: 강제로 연 창은 거리·블록을 보지 않는다
        return access.stillBlock() && player.canReachBlock(blockPos, 4.0);
    }

    @Override
    public boolean clickMenuButton(MenuPlayer player, int id) {
        if (isValidRecipeIndex(id)) {
            selectedRecipeIndex.set(id);
            setupResultSlot(id);
        }
        return true;
    }

    private boolean isValidRecipeIndex(int i) { return i >= 0 && i < recipes.size(); }

    @Override
    public void slotsChanged(Container container) {
        ItemStack stack = inputSlot.getItem();
        if (stack.itemId() != input.itemId() || stack.isEmpty() != input.isEmpty()) {
            input = stack;
            setupRecipeList(stack);
        }
        firePrepareResult(owner, resultSlot);
    }

    public void setupRecipeList(ItemStack stack) {
        recipes = new ArrayList<>();
        selectedRecipeIndex.set(-1);
        resultSlot.set(ItemStack.EMPTY);
        RecipeManager rm = owner.recipes();
        if (!stack.isEmpty() && rm != null) recipes = rm.findStonecutting(stack);
    }

    public void setupResultSlot() { setupResultSlot(selectedRecipeIndex.get()); }

    private void setupResultSlot(int index) {
        RecipeManager rm = owner.recipes();
        if (!recipes.isEmpty() && isValidRecipeIndex(index) && rm != null) {
            StonecuttingEntry e = recipes.get(index);
            recipeUsed = e.id();
            resultSlot.set(e.recipe().result().stack(rm.context()));
        } else {
            resultSlot.set(ItemStack.EMPTY);
            recipeUsed = null;
        }
        broadcastChanges();
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) { return slot.container != resultContainer && super.canTakeItemForPickAll(stack, slot); }

    @Override
    public ItemStack quickMoveStack(MenuPlayer player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return result;
        ItemStack stack = slot.getItem();
        result = stack;
        Moved moved;
        if (index == RESULT_SLOT) {
            // TODO(아이템 제작 훅): Item.onCraftedBy(stack, level, player)
            moved = moveItemStackTo(stack, INV_SLOT_START, USE_ROW_SLOT_END, true);
            if (!moved.changed()) return ItemStack.EMPTY;
            slot.onQuickCraft(moved.remaining(), result);
        } else if (index == INPUT_SLOT) {
            moved = moveItemStackTo(stack, INV_SLOT_START, USE_ROW_SLOT_END, false);
            if (!moved.changed()) return ItemStack.EMPTY;
        } else if (owner.recipes() != null && !owner.recipes().findStonecutting(stack).isEmpty()) {
            moved = moveItemStackTo(stack, INPUT_SLOT, RESULT_SLOT, false);
            if (!moved.changed()) return ItemStack.EMPTY;
        } else if (index >= INV_SLOT_START && index < INV_SLOT_END) {
            moved = moveItemStackTo(stack, USE_ROW_SLOT_START, USE_ROW_SLOT_END, false);
            if (!moved.changed()) return ItemStack.EMPTY;
        } else {   // 핫바
            moved = moveItemStackTo(stack, INV_SLOT_START, INV_SLOT_END, false);
            if (!moved.changed()) return ItemStack.EMPTY;
        }
        stack = moved.remaining();
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setCountInPlace(stack);
        if (stack.count() == result.count()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        if (index == RESULT_SLOT) player.drop(stack, false);   // 다 못 옮긴 결과는 발밑에 떨군다
        broadcastChanges();
        return result;
    }

    @Override
    public void removed(MenuPlayer player) {
        super.removed(player);
        resultContainer.removeNoUpdate(0);   // resultContainer.removeItemNoUpdate(1) — 결과는 돌려주지 않고 버린다
        clearContainer(player, inputContainer);
    }

    /** 바닐라 {@code StonecutterMenu#getNumRecipes}. */
    public int getNumRecipes() { return recipes.size(); }

    /** 바닐라 {@code StonecutterMenu#hasInputItem}: 입력 칸에 아이템이 있고 레시피 목록이 비지 않았다. */
    public boolean hasInputItem() { return inputSlot.hasItem() && !recipes.isEmpty(); }
}
