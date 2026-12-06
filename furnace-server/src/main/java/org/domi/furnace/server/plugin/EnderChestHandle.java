// 플레이어 엔더 상자(27칸)의 API 핸들. 서버 EnderChestInventory 는 메서드마다 잠그므로 어느 스레드에서든 안전하고 Future 가 바로 완료된다.
// 어느 엔더 상자 메뉴를 열든 같은 칸이라 열려 있는 창의 클라이언트 동기화는 그 창의 다음 틱 broadcastChanges 가 한다.
package org.domi.furnace.server.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.server.entity.EnderChestInventory;
import org.domi.furnace.server.entity.Player;

final class EnderChestHandle implements org.domi.furnace.api.inventory.Inventory {

    private final PluginHost host;
    private final Player p;

    EnderChestHandle(PluginHost host, Player p) {
        this.host = host;
        this.p = p;
    }

    private org.domi.furnace.server.world.ItemRegistry items() { return host.core().world().itemRegistry(); }

    @Override
    public String type() { return "minecraft:ender_chest"; }

    @Override
    public int size() { return EnderChestInventory.SIZE; }

    private static CompletableFuture<?> bad(int slot) { return CompletableFuture.failedFuture(new IndexOutOfBoundsException("slot " + slot)); }

    @Override
    @SuppressWarnings("unchecked")
    public CompletableFuture<ItemStack> get(int slot) {
        if (slot < 0 || slot >= EnderChestInventory.SIZE) return (CompletableFuture<ItemStack>) bad(slot);
        return CompletableFuture.completedFuture(ApiConvert.item(p.enderChest().get(slot), items()));
    }

    @Override
    @SuppressWarnings("unchecked")
    public CompletableFuture<Void> set(int slot, ItemStack item) {
        if (slot < 0 || slot >= EnderChestInventory.SIZE) return (CompletableFuture<Void>) bad(slot);
        try {
            p.enderChest().set(slot, ApiConvert.item(item, items()));
        } catch (IllegalArgumentException e) {
            return CompletableFuture.failedFuture(e);
        }
        return CompletableFuture.completedFuture(null);
    }

    /** 서버 칸은 불변 객체라 동일성 비교-교환을 같은 잠금 안에서 한다(읽기와 쓰기 사이 다른 스레드 쓰기를 덮지 않게, 실패하면 다시). */
    @Override
    @SuppressWarnings("unchecked")
    public CompletableFuture<Boolean> update(int slot, java.util.function.UnaryOperator<ItemStack> fn) {
        if (slot < 0 || slot >= EnderChestInventory.SIZE) return (CompletableFuture<Boolean>) bad(slot);
        try {
            EnderChestInventory e = p.enderChest();
            for (int attempt = 0; attempt < 64; attempt++) {
                org.domi.furnace.server.entity.ItemStack raw = e.get(slot);
                ItemStack cur = ApiConvert.item(raw, items());
                ItemStack next = fn.apply(cur);
                if (next == null || next == cur || next.equals(cur)) return CompletableFuture.completedFuture(false);
                if (e.replace(slot, raw, ApiConvert.item(next, items()))) return CompletableFuture.completedFuture(true);
            }
            return CompletableFuture.failedFuture(new IllegalStateException("ender chest slot " + slot + " kept changing"));
        } catch (Throwable t) {
            return CompletableFuture.failedFuture(t);
        }
    }

    @Override
    public CompletableFuture<List<ItemStack>> contents() {
        List<ItemStack> out = new ArrayList<>(EnderChestInventory.SIZE);
        for (org.domi.furnace.server.entity.ItemStack s : p.enderChest().snapshot()) out.add(ApiConvert.item(s, items()));
        return CompletableFuture.completedFuture(out);
    }
}
