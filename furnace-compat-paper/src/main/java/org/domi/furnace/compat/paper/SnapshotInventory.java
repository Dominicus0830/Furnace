// 플러그인 메뉴가 아닌 창(상자·화로·제작대·플레이어 2×2 제작 칸)의 위쪽 칸, 깔때기가 옮기는 용기, 양조대 — 이벤트가 가진 그 순간의 내용을 읽는다.
// Furnace 이벤트는 그 창이 어느 블록의 것인지 알리지 않아 쓰기는 UnsupportedFeature, getHolder() 는 null 이다. 이벤트 밖(getOpenInventory)에서는
// 내용도 모르므로 읽기도 UnsupportedFeature 다. 이벤트가 결과를 되돌려 받는 칸(제작 준비 이벤트의 결과 칸)만 쓸 수 있다 — 쓴 값은 이 사본에 남고
// 다리가 이벤트 뒤에 읽어 Furnace 이벤트로 옮긴다. 이 클래스는 그 사본 칸(Furnace Inventory)만 만든다 — 플러그인이 받는 객체는 Paper 와 같은
// CraftInventory·CraftInventoryCrafting 등이다(T-264 P2b).
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntPredicate;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.craftbukkit.inventory.CraftInventory;

public final class SnapshotInventory {

    private static final IntPredicate READ_ONLY = i -> false;

    private SnapshotInventory() {}

    /** 읽기만 하는 사본 칸. */
    public static org.domi.furnace.api.inventory.Inventory slots(String key, List<org.domi.furnace.api.item.ItemStack> contents, int size) {
        return new Slots(key, contents, size, READ_ONLY);
    }

    /** writable: 쓸 수 있는 칸. */
    public static org.domi.furnace.api.inventory.Inventory slots(String key, List<org.domi.furnace.api.item.ItemStack> contents, int size, IntPredicate writable) {
        return new Slots(key, contents, size, writable);
    }

    /**
     * 이벤트의 창 칸: 읽기는 이벤트 순간의 사본, 사본에 쓸 수 없는 칸은 live(지금 서버 창의 같은 칸, 없으면 null)에 쓰고 사본도 맞춘다(Paper 는 창에 바로 쓴다).
     */
    static org.domi.furnace.api.inventory.Inventory slots(String key, List<org.domi.furnace.api.item.ItemStack> contents, int size, IntPredicate writable,
                                                          java.util.function.Supplier<org.domi.furnace.api.inventory.Inventory> live) {
        Slots s = new Slots(key, contents, size, writable);
        s.live = live;
        return s;
    }

    /** 종류별 클래스가 없는 창의 위쪽 칸 — Paper 처럼 CraftInventory 그대로. */
    static CraftInventory of(InventoryType type, List<org.domi.furnace.api.item.ItemStack> contents, int size, String key) {
        return new CraftInventory(slots(key, contents, size), type, () -> null);
    }

    /** writable: 쓸 수 있는 칸, location: getLocation()(모르면 null). */
    static CraftInventory of(InventoryType type, List<org.domi.furnace.api.item.ItemStack> contents, int size, String key, IntPredicate writable,
                             org.bukkit.Location location) {
        return new CraftInventory(slots(key, contents, size, writable), type, () -> null).locatedAt(location);
    }

    /** 모든 칸을 쓸 수 있는 메모리 칸(블록 상태의 사본 인벤토리용). */
    static org.domi.furnace.api.inventory.Inventory memory(String type, List<org.domi.furnace.api.item.ItemStack> contents, int size) {
        return new Slots(type, contents, size, i -> true);
    }

    private static final class Slots implements org.domi.furnace.api.inventory.Inventory {
        private final String type;
        /**
         * 읽는 칸 목록(null = 내용 모름). 이벤트 스냅샷의 게으른 목록(LazyList, 불변)이면 그대로 들고 처음 쓸 때 복사한다 — 처리기가 읽는 칸만
         * Furnace 아이템으로 바뀐다(T-033). 그 밖의 목록은 예전처럼 받을 때 복사한다. this 로 잠근다.
         */
        private List<org.domi.furnace.api.item.ItemStack> items;
        private boolean copied;
        private final boolean known;
        private final int size;
        private final IntPredicate writable;
        /** 사본에 못 쓰는 칸을 대신 쓸 지금 서버 창(없으면 null). */
        private java.util.function.Supplier<org.domi.furnace.api.inventory.Inventory> live;

        Slots(String type, List<org.domi.furnace.api.item.ItemStack> contents, int size, IntPredicate writable) {
            this.type = type;
            this.copied = !(contents instanceof org.domi.furnace.api.event.LazyList<?>);
            this.known = contents != null;
            this.items = contents == null ? null : copied ? new ArrayList<>(contents) : contents;
            this.size = size;
            this.writable = writable;
        }

        /** 쓸 수 있는 사본(처음 쓸 때 만든다). this 를 잡고 부른다. */
        private List<org.domi.furnace.api.item.ItemStack> writableItems() {
            if (!copied) {
                items = new ArrayList<>(items);
                copied = true;
            }
            return items;
        }

        private UnsupportedFeature unknown() {
            return new UnsupportedFeature("reading Inventory (" + type + ")", "outside an event the content of a window that is not a plugin menu is unknown - read it inside an inventory event");
        }

        @Override
        public String type() { return type; }

        @Override
        public int size() { return size; }

        @Override
        public CompletableFuture<org.domi.furnace.api.item.ItemStack> get(int slot) {
            if (!known) return CompletableFuture.failedFuture(unknown());
            if (slot < 0 || slot >= size) return CompletableFuture.failedFuture(new IndexOutOfBoundsException("Index " + slot + " out of bounds for length " + size));
            synchronized (this) {
                return CompletableFuture.completedFuture(slot < items.size() ? items.get(slot) : org.domi.furnace.api.item.ItemStack.EMPTY);
            }
        }

        @Override
        public CompletableFuture<Void> set(int slot, org.domi.furnace.api.item.ItemStack item) {
            if (known && slot >= 0 && slot < size && writable.test(slot)) {
                synchronized (this) {
                    var w = writableItems();
                    while (w.size() <= slot) w.add(org.domi.furnace.api.item.ItemStack.EMPTY);
                    w.set(slot, item);
                }
                return CompletableFuture.completedFuture(null);
            }
            var window = window(slot);
            if (window != null) return window.set(slot, item).thenRun(() -> remember(slot, item));
            return CompletableFuture.failedFuture(new UnsupportedFeature("Inventory#setItem(" + type + ")",
                    "that window is not open at this point of the event, so this slot cannot be written - write after the event (entity scheduler) or with the Furnace block API"));
        }

        /** 사본에 못 쓰는 칸의 지금 서버 창. */
        private org.domi.furnace.api.inventory.Inventory window(int slot) {
            if (!known || live == null || slot < 0 || slot >= size) return null;
            var window = live.get();
            return window != null && slot < window.size() ? window : null;
        }

        private synchronized void remember(int slot, org.domi.furnace.api.item.ItemStack item) {
            var w = writableItems();
            while (w.size() <= slot) w.add(org.domi.furnace.api.item.ItemStack.EMPTY);
            w.set(slot, item);
        }

        @Override
        public CompletableFuture<Boolean> update(int slot, java.util.function.UnaryOperator<org.domi.furnace.api.item.ItemStack> fn) {
            // 칸을 쓸 수 없는 경우의 결과는 set 과 같다(모르는 내용·범위 밖·못 쓰는 칸 모두 UnsupportedFeature)
            if (known && slot >= 0 && slot < size && writable.test(slot)) {
                try {
                    synchronized (this) {
                        org.domi.furnace.api.item.ItemStack cur = slot < items.size() ? items.get(slot) : org.domi.furnace.api.item.ItemStack.EMPTY;
                        org.domi.furnace.api.item.ItemStack next = fn.apply(cur);
                        if (next == null || next == cur || next.equals(cur)) return CompletableFuture.completedFuture(false);
                        var w = writableItems();
                        while (w.size() <= slot) w.add(org.domi.furnace.api.item.ItemStack.EMPTY);
                        w.set(slot, next);
                    }
                    return CompletableFuture.completedFuture(true);
                } catch (RuntimeException e) {
                    return CompletableFuture.failedFuture(e);
                }
            }
            var window = window(slot);
            if (window != null) return window.update(slot, fn).thenApply(changed -> {
                if (changed) remember(slot, window.get(slot).join());
                return changed;
            });
            return CompletableFuture.failedFuture(new UnsupportedFeature("Inventory#setItem(" + type + ")",
                    "that window is not open at this point of the event, so this slot cannot be written - write after the event (entity scheduler) or with the Furnace block API"));
        }

        @Override
        public CompletableFuture<List<org.domi.furnace.api.item.ItemStack>> contents() {
            if (!known) return CompletableFuture.failedFuture(unknown());
            List<org.domi.furnace.api.item.ItemStack> out = new ArrayList<>(size);
            synchronized (this) {
                for (int i = 0; i < size; i++) out.add(i < items.size() ? items.get(i) : org.domi.furnace.api.item.ItemStack.EMPTY);
            }
            return CompletableFuture.completedFuture(out);
        }
    }
}
