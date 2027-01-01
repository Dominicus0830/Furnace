// InventoryOpenEvent 동안의 창 위쪽 칸: 창이 아직 플레이어에게 붙기 전이라 이 손잡이로만 읽고 쓴다(Paper 는 그때도 용기에 바로 쓴다).
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.server.menu.AbstractContainerMenu;

/** 이벤트가 도는 스레드(창을 여는 region)에서만 쓴다. */
final class OpeningTopInventory implements org.domi.furnace.api.inventory.Inventory {

    private final AbstractContainerMenu menu;
    private final int size;
    private final org.domi.furnace.server.world.ItemRegistry items;

    OpeningTopInventory(AbstractContainerMenu menu, int size, org.domi.furnace.server.world.ItemRegistry items) {
        this.menu = menu;
        this.size = size;
        this.items = items;
    }

    @Override public String type() { return ApiConvert.menuType(menu); }

    @Override public int size() { return size; }

    private <T> CompletableFuture<T> now(int slot, java.util.function.Supplier<T> task) {
        if (slot < 0 || slot >= size) return CompletableFuture.failedFuture(new IndexOutOfBoundsException("Index " + slot + " out of bounds for length " + size));
        try {
            return CompletableFuture.completedFuture(task.get());
        } catch (RuntimeException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    private ItemStack read(int slot) { return ApiConvert.item(menu.getSlot(slot).getItem(), items); }

    private void write(int slot, ItemStack item) { menu.getSlot(slot).set(ApiConvert.item(item, items)); }

    @Override public CompletableFuture<ItemStack> get(int slot) { return now(slot, () -> read(slot)); }

    @Override public CompletableFuture<Void> set(int slot, ItemStack item) {
        return now(slot, () -> {
            write(slot, item);
            return null;
        });
    }

    @Override public CompletableFuture<List<ItemStack>> contents() {
        List<ItemStack> out = new ArrayList<>(size);
        for (int i = 0; i < size; i++) out.add(read(i));
        return CompletableFuture.completedFuture(out);
    }

    @Override public CompletableFuture<Boolean> update(int slot, java.util.function.UnaryOperator<ItemStack> fn) {
        return now(slot, () -> {
            ItemStack before = read(slot), after = fn.apply(before);
            if (after == null || after == before || after.equals(before)) return false;
            write(slot, after);
            return true;
        });
    }
}
