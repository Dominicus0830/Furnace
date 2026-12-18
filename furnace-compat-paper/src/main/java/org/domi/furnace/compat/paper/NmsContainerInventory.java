package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.UnaryOperator;
import net.minecraft.world.Container;
import org.domi.furnace.api.inventory.Inventory;
import org.domi.furnace.api.item.ItemStack;

/**
 * NMS {@link Container} 를 Furnace {@link Inventory} 로 보이는 다리(Paper {@code new CraftInventory(Container)} 자리 —
 * CraftBlockInventoryHolder 가 쓴다). 컨테이너는 플러그인이 만든 제 칸 저장소(또는 창 컨테이너 거울)이므로 읽고 쓰기는 부른 스레드에서 곧바로 끝난다.
 */
public final class NmsContainerInventory implements Inventory {

    private final Container container;

    public NmsContainerInventory(Container container) { this.container = java.util.Objects.requireNonNull(container, "container"); }

    public Container container() { return container; }

    @Override
    public String type() { return "minecraft:generic"; }

    @Override
    public int size() { return container.getContainerSize(); }

    private static ItemStack read(net.minecraft.world.item.ItemStack s) {
        if (s == null || s.isEmpty()) return ItemStack.EMPTY;
        ItemStack v = s.furnaceValue();
        return new ItemStack(v.type(), s.getCount(), v.components(), v.removedComponents());
    }

    private void check(int slot) {
        if (slot < 0 || slot >= container.getContainerSize()) throw new IndexOutOfBoundsException("slot " + slot + " of " + container.getContainerSize());
    }

    @Override
    public CompletableFuture<ItemStack> get(int slot) {
        try {
            check(slot);
            return CompletableFuture.completedFuture(read(container.getItem(slot)));
        } catch (RuntimeException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    @Override
    public CompletableFuture<Void> set(int slot, ItemStack item) {
        try {
            check(slot);
            container.setItem(slot, item == null || item.isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY
                    : net.minecraft.world.item.ItemStack.fromFurnace(item, item.amount()));
            return CompletableFuture.completedFuture(null);
        } catch (RuntimeException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    @Override
    public CompletableFuture<List<ItemStack>> contents() {
        List<ItemStack> all = new ArrayList<>(container.getContainerSize());
        for (int i = 0; i < container.getContainerSize(); i++) all.add(read(container.getItem(i)));
        return CompletableFuture.completedFuture(all);
    }

    @Override
    public synchronized CompletableFuture<Boolean> update(int slot, UnaryOperator<ItemStack> fn) {
        try {
            check(slot);
            ItemStack now = read(container.getItem(slot));
            ItemStack next = fn.apply(now);
            if (next == null || next == now || next.equals(now)) return CompletableFuture.completedFuture(false);
            return set(slot, next).thenApply(v -> true);
        } catch (RuntimeException e) {
            return CompletableFuture.failedFuture(e);
        }
    }
}
