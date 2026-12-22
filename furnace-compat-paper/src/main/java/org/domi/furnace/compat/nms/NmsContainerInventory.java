package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/**
 * 플러그인 NMS 컨테이너를 Furnace 인벤토리 핸들로 보인다({@code new CraftInventory(container)} — Paper 는 컨테이너를 그대로 감싼다). 컨테이너는 플러그인이 쥔 객체라
 * region 소유가 없어 부른 스레드에서 바로 읽고 쓴다.
 */
public final class NmsContainerInventory implements org.domi.furnace.api.inventory.Inventory {

    private final Container container;
    /** container 칸 뒤에 이어지는 칸(결과 칸 따로 있는 창 — 숫돌·제작). 없으면 null. */
    private final Container more;

    public NmsContainerInventory(Container container) { this(container, null); }

    /** 두 컨테이너를 앞뒤로 이은 인벤토리(Paper CraftResultInventory·CraftInventoryCrafting 의 칸 번호). */
    public NmsContainerInventory(Container container, Container more) {
        this.container = java.util.Objects.requireNonNull(container, "container");
        this.more = more;
    }

    /** 제작 격자가 기억하는 지금 레시피(없으면 null). */
    public static org.bukkit.inventory.Recipe currentRecipe(Container matrix) { return NmsRecipeManager.currentRecipe(matrix); }

    /** 앞쪽 컨테이너. */
    public Container container() { return container; }

    /** 뒤쪽 컨테이너(없으면 null). */
    public Container more() { return more; }

    private ItemStack at(int slot) {
        int first = container.getContainerSize();
        return more != null && slot >= first ? more.getItem(slot - first) : container.getItem(slot);
    }

    @Override
    public String type() { return "container"; }

    @Override
    public int size() { return container.getContainerSize() + (more == null ? 0 : more.getContainerSize()); }

    @Override
    public CompletableFuture<org.domi.furnace.api.item.ItemStack> get(int slot) {
        return CompletableFuture.completedFuture(at(slot).furnaceValue());
    }

    @Override
    public CompletableFuture<Void> set(int slot, org.domi.furnace.api.item.ItemStack item) {
        ItemStack stack = item.isEmpty() ? ItemStack.EMPTY : ItemStack.fromFurnace(item, item.amount());
        int first = container.getContainerSize();
        if (more != null && slot >= first) more.setItem(slot - first, stack);
        else container.setItem(slot, stack);
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<List<org.domi.furnace.api.item.ItemStack>> contents() {
        List<org.domi.furnace.api.item.ItemStack> out = new ArrayList<>(size());
        for (int i = 0; i < size(); i++) out.add(at(i).furnaceValue());
        return CompletableFuture.completedFuture(out);
    }

    @Override
    public CompletableFuture<Boolean> update(int slot, java.util.function.UnaryOperator<org.domi.furnace.api.item.ItemStack> fn) {
        var before = at(slot).furnaceValue();
        var after = fn.apply(before);
        if (after == null || after.equals(before)) return CompletableFuture.completedFuture(false);
        set(slot, after);
        return CompletableFuture.completedFuture(true);
    }
}
