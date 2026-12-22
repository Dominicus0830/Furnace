package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.domi.furnace.api.item.ItemStack;

/**
 * NMS 창의 앞쪽 칸 몇 개를 Furnace 인벤토리 핸들로 보인다: {@code getOpenInventory().getTopInventory()} 가 창의 지금 칸을 읽고 쓰게 한다. 서버 창의 보기면
 * 서버 칸(창과 같은 잠금·스레드 규칙, 닫힌 창이면 거절), 월드 밖 플레이어의 창이면 그 객체의 칸이다.
 */
public final class NmsSlotInventory implements org.domi.furnace.api.inventory.Inventory {

    private final String type;
    private final List<Slot> slots;

    public NmsSlotInventory(String type, AbstractContainerMenu menu, int size) {
        this.type = type;
        this.slots = List.copyOf(menu.slots.subList(0, size));
    }

    @Override
    public String type() { return type; }

    @Override
    public int size() { return slots.size(); }

    private static <T> CompletableFuture<T> now(java.util.function.Supplier<T> task) {
        try {
            return CompletableFuture.completedFuture(task.get());
        } catch (RuntimeException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    @Override
    public CompletableFuture<ItemStack> get(int slot) { return now(() -> slots.get(slot).getItem().furnaceValue()); }

    private void put(int slot, ItemStack item) {
        slots.get(slot).set(item.isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY : net.minecraft.world.item.ItemStack.fromFurnace(item, item.amount()));
    }

    @Override
    public CompletableFuture<Void> set(int slot, ItemStack item) {
        return now(() -> {
            put(slot, item);
            return null;
        });
    }

    @Override
    public CompletableFuture<Boolean> update(int slot, java.util.function.UnaryOperator<ItemStack> fn) {
        return now(() -> {
            ItemStack before = slots.get(slot).getItem().furnaceValue(), after = fn.apply(before);
            if (after == null || after.equals(before)) return false;
            put(slot, after);
            return true;
        });
    }

    @Override
    public CompletableFuture<List<ItemStack>> contents() {
        return now(() -> {
            List<ItemStack> out = new ArrayList<>(slots.size());
            for (Slot s : slots) out.add(s.getItem().furnaceValue());
            return out;
        });
    }
}
