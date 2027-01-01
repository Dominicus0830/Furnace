package org.domi.furnace.compat.nms;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * 창의 결과 칸을 {@code ResultContainer} 로 보인다(Paper {@code CraftResultInventory#getResultInventory}). 칸 읽기·쓰기는 {@link NmsHandleContainer} 처럼 그 인벤토리의 지금 값이고,
 * 쓴 레시피는 플러그인이 넣은 것(없으면 used 가 준 것)이다. 차이: 플러그인이 {@code setRecipeUsed} 로 넣은 레시피는 이 보기에만 남고, 서버 창이 결과를 꺼낼 때 주는
 * 레시피 해금은 서버가 고른 레시피대로다(Furnace 창은 이벤트마다 새 보기를 만든다).
 */
public final class NmsHandleResultContainer extends ResultContainer {

    private final NmsHandleContainer cells;
    private final Supplier<org.bukkit.inventory.Recipe> used;
    private boolean given;

    private NmsHandleResultContainer(NmsHandleContainer cells, Supplier<org.bukkit.inventory.Recipe> used) {
        this.cells = cells;
        this.used = used;
    }

    /** cells 는 결과 칸 하나, used 는 플러그인이 넣지 않았을 때의 레시피. */
    public static Container of(NmsHandleContainer cells, Supplier<org.bukkit.inventory.Recipe> used) { return new NmsHandleResultContainer(cells, used); }

    /** {@code CraftInventorySmithing#getRecipe}: 이 결과 칸이 기억하는 레시피의 Bukkit 꼴. */
    public org.bukkit.inventory.Recipe furnaceRecipe() { return given ? NmsRecipeManager.toBukkitOrNull(super.getRecipeUsed()) : used.get(); }

    @Override public int getContainerSize() { return cells.getContainerSize(); }

    @Override public boolean isEmpty() { return cells.isEmpty(); }

    /** 바닐라 ResultContainer 는 칸 번호와 상관없이 하나뿐인 결과 칸이다. */
    @Override public ItemStack getItem(int slot) { return cells.getItem(0); }

    @Override public ItemStack removeItem(int slot, int amount) { return cells.removeItemNoUpdate(0); }

    @Override public ItemStack removeItemNoUpdate(int slot) { return cells.removeItemNoUpdate(0); }

    @Override public void setItem(int slot, ItemStack stack) { cells.setItem(0, stack); }

    @Override public void clearContent() { cells.clearContent(); }

    @Override public List<ItemStack> getContents() { return cells.getContents(); }

    @Override
    public void setRecipeUsed(RecipeHolder<?> recipe) {
        given = true;
        super.setRecipeUsed(recipe);
    }

    @Override public RecipeHolder<?> getRecipeUsed() { return given ? super.getRecipeUsed() : NmsRecipeManager.ofBukkit(used.get()); }
}
