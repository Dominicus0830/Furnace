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

    public NmsContainerInventory(Container container) { this.container = java.util.Objects.requireNonNull(container, "container"); }

    public Container container() { return container; }

    @Override
    public String type() { return "container"; }

    @Override
    public int size() { return container.getContainerSize(); }

    @Override
    public CompletableFuture<org.domi.furnace.api.item.ItemStack> get(int slot) {
        return CompletableFuture.completedFuture(container.getItem(slot).furnaceValue());
    }

    @Override
    public CompletableFuture<Void> set(int slot, org.domi.furnace.api.item.ItemStack item) {
        container.setItem(slot, item.isEmpty() ? ItemStack.EMPTY : ItemStack.fromFurnace(item, item.amount()));
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<List<org.domi.furnace.api.item.ItemStack>> contents() {
        List<org.domi.furnace.api.item.ItemStack> out = new ArrayList<>(size());
        for (int i = 0; i < size(); i++) out.add(container.getItem(i).furnaceValue());
        return CompletableFuture.completedFuture(out);
    }

    @Override
    public CompletableFuture<Boolean> update(int slot, java.util.function.UnaryOperator<org.domi.furnace.api.item.ItemStack> fn) {
        var before = container.getItem(slot).furnaceValue();
        var after = fn.apply(before);
        if (after == null || after.equals(before)) return CompletableFuture.completedFuture(false);
        set(slot, after);
        return CompletableFuture.completedFuture(true);
    }
}
