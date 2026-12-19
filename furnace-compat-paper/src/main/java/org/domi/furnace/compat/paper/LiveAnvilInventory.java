package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.internal.port.PluginMenuPort;
import org.domi.furnace.compat.nms.NmsPluginMenus;

/**
 * 플러그인이 NMS 로 만든 모루({@code AnvilMenu#getBukkitView().getTopInventory()})의 Bukkit 인벤토리 — 칸 0~2 와 이름·비용을 그 서버 모루에서 바로 읽고 쓴다
 * (Paper CraftInventoryAnvil 이 NMS 컨테이너를 감싸는 것과 같다). 같은 서버 창의 이벤트 모루와 같다(equals).
 */
@SuppressWarnings("removal")
public final class LiveAnvilInventory extends org.bukkit.craftbukkit.inventory.CraftInventoryAnvil {

    private final net.minecraft.world.inventory.AnvilMenu menu;

    public LiveAnvilInventory(net.minecraft.world.inventory.AnvilMenu menu, Object window) {
        super(new Slots(menu), null, window);
        this.menu = menu;
    }

    private PluginMenuPort port() { return NmsPluginMenus.port(); }

    private int intField(int field) { return port().anvilInt(menu.furnacePortPlayer(), menu.furnacePortContainerId(), field); }

    private void setIntField(int field, int value) { port().setAnvilInt(menu.furnacePortPlayer(), menu.furnacePortContainerId(), field, value); }

    @Override
    public String getRenameText() { return port().anvilItemName(menu.furnacePortPlayer(), menu.furnacePortContainerId()); }

    @Override
    public int getRepairCostAmount() { return intField(PluginMenuPort.ANVIL_REPAIR_ITEM_COUNT_COST); }

    @Override
    public void setRepairCostAmount(int amount) { setIntField(PluginMenuPort.ANVIL_REPAIR_ITEM_COUNT_COST, amount); }

    @Override
    public int getRepairCost() { return intField(PluginMenuPort.ANVIL_COST); }

    @Override
    public void setRepairCost(int levels) { setIntField(PluginMenuPort.ANVIL_COST, levels); }

    @Override
    public int getMaximumRepairCost() { return intField(PluginMenuPort.ANVIL_MAXIMUM_REPAIR_COST); }

    @Override
    public void setMaximumRepairCost(int levels) {
        if (levels < 0) throw new IllegalArgumentException("Maximum repair cost must be positive (or 0)");
        setIntField(PluginMenuPort.ANVIL_MAXIMUM_REPAIR_COST, levels);
    }

    @Override
    public boolean furnaceBypassesEnchantmentLevelRestriction() { return intField(PluginMenuPort.ANVIL_BYPASS_LEVEL_RESTRICTION) != 0; }

    @Override
    public void furnaceBypassEnchantmentLevelRestriction(boolean bypass) { setIntField(PluginMenuPort.ANVIL_BYPASS_LEVEL_RESTRICTION, bypass ? 1 : 0); }

    /** 칸 0~2: 그 창의 칸 거울(서버 모루 칸)을 바로 읽고 쓴다 — 쓰기는 Paper 처럼 입력이 바뀌면 결과를 다시 구한다. */
    private record Slots(net.minecraft.world.inventory.AnvilMenu menu) implements org.domi.furnace.api.inventory.Inventory {
        private static final int SIZE = 3;

        @Override public String type() { return "minecraft:anvil"; }

        @Override public int size() { return SIZE; }

        private static <T> CompletableFuture<T> outOfRange(int slot) {
            return CompletableFuture.failedFuture(new IndexOutOfBoundsException("Index " + slot + " out of bounds for length " + SIZE));
        }

        private org.domi.furnace.api.item.ItemStack read(int slot) { return menu.getSlot(slot).getItem().furnaceValue(); }

        private void write(int slot, org.domi.furnace.api.item.ItemStack item) {
            var s = menu.getSlot(slot);
            var nms = item == null || item.isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY : net.minecraft.world.item.ItemStack.fromFurnace(item, item.amount());
            s.container.setItem(s.getContainerSlot(), nms);
            s.container.setChanged();
        }

        @Override
        public CompletableFuture<org.domi.furnace.api.item.ItemStack> get(int slot) {
            if (slot < 0 || slot >= SIZE) return outOfRange(slot);
            try {
                return CompletableFuture.completedFuture(read(slot));
            } catch (RuntimeException e) {
                return CompletableFuture.failedFuture(e);
            }
        }

        @Override
        public CompletableFuture<Void> set(int slot, org.domi.furnace.api.item.ItemStack item) {
            if (slot < 0 || slot >= SIZE) return outOfRange(slot);
            try {
                write(slot, item);
                return CompletableFuture.completedFuture(null);
            } catch (RuntimeException e) {
                return CompletableFuture.failedFuture(e);
            }
        }

        @Override
        public CompletableFuture<List<org.domi.furnace.api.item.ItemStack>> contents() {
            try {
                List<org.domi.furnace.api.item.ItemStack> out = new ArrayList<>(SIZE);
                for (int i = 0; i < SIZE; i++) out.add(read(i));
                return CompletableFuture.completedFuture(out);
            } catch (RuntimeException e) {
                return CompletableFuture.failedFuture(e);
            }
        }

        @Override
        public CompletableFuture<Boolean> update(int slot, java.util.function.UnaryOperator<org.domi.furnace.api.item.ItemStack> fn) {
            if (slot < 0 || slot >= SIZE) return outOfRange(slot);
            try {
                var s = menu.getSlot(slot);
                for (;;) {   // 비교-교환: 그새 칸이 바뀌었으면 다시 읽어 fn 을 다시 부른다(Inventory#update 계약)
                    var now = read(slot);
                    var next = fn.apply(now);
                    if (next == null || next == now || next.equals(now)) return CompletableFuture.completedFuture(false);
                    if (org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.Container$getItem$replace(s.container, s.getContainerSlot(), now, next)) {
                        s.container.setChanged();
                        return CompletableFuture.completedFuture(true);
                    }
                }
            } catch (RuntimeException e) {
                return CompletableFuture.failedFuture(e);
            }
        }
    }
}
