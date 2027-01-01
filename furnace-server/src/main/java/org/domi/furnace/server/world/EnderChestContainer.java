// 엔더 상자 메뉴의 용기: 플레이어의 엔더 인벤토리(EnderChestInventory 27칸)를 보여 주고, 여는 수·소리는 그 엔더 상자 블록 엔티티가 센다.
package org.domi.furnace.server.world;

import org.domi.furnace.server.block.entity.EnderChestBlockEntity;
import org.domi.furnace.server.block.entity.OpenersBlockEntity;
import org.domi.furnace.server.entity.EnderChestInventory;
import org.domi.furnace.server.entity.ItemStack;

public final class EnderChestContainer extends OpenableContainer {

    private final EnderChestInventory storage;
    private final EnderChestBlockEntity chest;

    /** chest 가 null 이면 블록 없이 연 창(플러그인 openInventory) — 여는 수를 세지 않고 늘 유효하다. */
    public EnderChestContainer(EnderChestInventory storage, EnderChestBlockEntity chest, RegionRunner runner) {
        super(runner);
        this.storage = storage;
        this.chest = chest;
    }

    /** 이 상자를 보는 창의 클릭 하나({@link EnderChestInventory#click}). */
    public boolean click(Runnable body) { return storage.click(body); }

    @Override public OpenersBlockEntity opener() { return chest; }

    @Override public void startOpen(org.domi.furnace.server.menu.MenuPlayer player) { if (chest != null) super.startOpen(player); }

    @Override public void stopOpen(org.domi.furnace.server.menu.MenuPlayer player) { if (chest != null) super.stopOpen(player); }

    @Override public boolean stillValid(org.domi.furnace.server.menu.MenuPlayer player) { return chest == null || super.stillValid(player); }

    @Override public int size() { return EnderChestInventory.SIZE; }

    @Override public ItemStack get(int i) { return storage.get(i); }

    @Override public void set(int i, ItemStack s) { storage.set(i, s == null ? null : clamp(s)); }

    @Override public ItemStack remove(int i, int amount) {
        ItemStack cur = storage.get(i);
        if (cur.isEmpty() || amount <= 0) return ItemStack.EMPTY;
        int n = Math.min(amount, cur.count());
        storage.set(i, cur.withCount(cur.count() - n));
        return cur.withCount(n);
    }

    @Override public ItemStack removeNoUpdate(int i) {
        ItemStack cur = storage.get(i);
        storage.set(i, ItemStack.EMPTY);
        return cur;
    }

    @Override public void setChanged() { }
}
