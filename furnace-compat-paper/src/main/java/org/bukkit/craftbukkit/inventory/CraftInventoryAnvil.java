package org.bukkit.craftbukkit.inventory;

import org.domi.furnace.compat.paper.EventInventories;

/**
 * 모루(Paper 와 같은 이름 — T-264): 0 첫째, 1 둘째, 2 결과. 이벤트의 모루는 칸 사본이고 비용·이름은 PrepareAnvilEvent 안에서만 안다(state).
 * 플러그인이 NMS 로 만든 모루의 보기(LiveAnvilInventory)는 서버 모루를 바로 읽고 쓴다.
 * <p>같음: Paper {@code CraftInventory.equals} 는 감싼 NMS 컨테이너가 같으면 같다 — 여기서는 같은 서버 창(window)의 모루면 같다(이벤트 사본과 플러그인이 든 보기도).
 */
@SuppressWarnings("removal")   // 옛 이름(AnvilInventory 비용 메서드)도 Paper 처럼 받는다
public class CraftInventoryAnvil extends CraftResultInventory implements org.bukkit.inventory.AnvilInventory {
    private final EventInventories.AnvilState state;
    /** 이 모루 창의 서버 창 객체(모르면 null — 그때는 같은 객체만 같다). */
    private final Object window;

    /** 플러그인이 만든 모루의 메뉴(Paper 생성자). 서버 창의 것이면 null. */
    private final net.minecraft.world.inventory.AnvilMenu menu;
    private final org.bukkit.Location location;

    /** Paper 생성자: 플러그인이 만든 재료·결과 칸과 그 모루 메뉴. 비용·이름은 메뉴의 값이다. */
    public CraftInventoryAnvil(org.bukkit.Location location, net.minecraft.world.Container inventory, net.minecraft.world.Container resultInventory,
            net.minecraft.world.inventory.AnvilMenu container) {
        super(inventory, resultInventory, org.bukkit.event.inventory.InventoryType.ANVIL);
        this.state = null;
        this.window = null;
        this.menu = java.util.Objects.requireNonNull(container, "container");
        this.location = location;
    }

    @Override
    public org.bukkit.Location getLocation() { return menu != null ? location : super.getLocation(); }

    /** state: 모루 결과를 정하는 순간의 값(그 밖의 이벤트면 null). */
    public CraftInventoryAnvil(org.domi.furnace.api.inventory.Inventory handle, EventInventories.AnvilState state) {
        this(handle, state, null);
    }

    public CraftInventoryAnvil(org.domi.furnace.api.inventory.Inventory handle, EventInventories.AnvilState state, Object window) {
        super(handle, org.bukkit.event.inventory.InventoryType.ANVIL, () -> null);
        this.state = state;
        this.window = window;
        this.menu = null;
        this.location = null;
    }

    private EventInventories.AnvilState state(String what) {
        if (state == null) throw EventInventories.anvilUnknown(what);
        return state;
    }

    @Override
    public String getRenameText() { return menu != null ? org.domi.furnace.compat.nms.NmsPluginMenus.itemName(menu) : state("AnvilInventory#getRenameText").renameText; }

    @Override
    public int getRepairCostAmount() {
        if (menu != null) return org.domi.furnace.compat.nms.NmsPluginMenus.repairItemCountCost(menu);
        throw EventInventories.anvilUnknown("AnvilInventory#getRepairCostAmount");
    }

    @Override
    public void setRepairCostAmount(int amount) {
        if (menu == null) throw EventInventories.anvilFixed("AnvilInventory#setRepairCostAmount");
        org.domi.furnace.compat.nms.NmsPluginMenus.repairItemCountCost(menu, amount);
    }

    @Override
    public int getRepairCost() { return menu != null ? org.domi.furnace.compat.nms.NmsPluginMenus.cost(menu).get() : state("AnvilInventory#getRepairCost").repairCost; }

    @Override
    public void setRepairCost(int levels) {
        if (menu != null) org.domi.furnace.compat.nms.NmsPluginMenus.cost(menu).set(levels);
        else state("AnvilInventory#setRepairCost").repairCost = levels;
    }

    @Override
    public int getMaximumRepairCost() {
        if (menu != null) return org.domi.furnace.compat.nms.NmsPluginMenus.maximumRepairCost(menu);
        return state == null ? EventInventories.AnvilState.MAX_REPAIR_COST : state.maximumRepairCost;
    }

    @Override
    public void setMaximumRepairCost(int levels) {
        if (levels < 0) throw new IllegalArgumentException("Maximum repair cost must be positive (or 0)");
        if (menu != null) org.domi.furnace.compat.nms.NmsPluginMenus.maximumRepairCost(menu, levels);
        else if (state != null) state.maximumRepairCost = levels;
        else if (levels != EventInventories.AnvilState.MAX_REPAIR_COST) throw EventInventories.anvilUnknown("AnvilInventory#setMaximumRepairCost");
    }

    /** Paper AnvilView#bypassesEnchantmentLevelRestriction(이벤트 모루는 늘 거짓 — 우회는 플러그인 모루만). */
    public boolean furnaceBypassesEnchantmentLevelRestriction() { return false; }

    public void furnaceBypassEnchantmentLevelRestriction(boolean bypass) {
        if (bypass) throw EventInventories.anvilFixed("AnvilView#bypassEnchantmentLevelRestriction");
    }

    /** 다리가 이벤트 뒤에 바뀐 비용을 읽는다(모르면 null). */
    public EventInventories.AnvilState furnaceState() { return state; }

    /** 이 모루 창의 서버 창 객체(모르면 null). */
    public Object furnaceWindow() { return window; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return window != null && o instanceof CraftInventoryAnvil a && a.window == window;
    }

    @Override
    public int hashCode() { return window != null ? System.identityHashCode(window) : System.identityHashCode(this); }
}
