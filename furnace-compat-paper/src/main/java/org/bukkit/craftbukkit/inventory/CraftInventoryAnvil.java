package org.bukkit.craftbukkit.inventory;

import org.domi.furnace.api.internal.ChunkInternals;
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

    /** 플러그인이 Paper 생성자로 만든 모루면 참 — 비용·이름은 Paper 처럼 이 객체의 값이다. */
    private final boolean own;
    private final org.bukkit.Location location;
    private int ownRepairCost, ownRepairCostAmount, ownMaximumRepairCost = EventInventories.AnvilState.MAX_REPAIR_COST;

    /** Paper 생성자: 플러그인이 만든 재료·결과 칸. */
    public CraftInventoryAnvil(org.bukkit.Location location, net.minecraft.world.Container inventory, net.minecraft.world.Container resultInventory) {
        super(inventory, resultInventory, org.bukkit.event.inventory.InventoryType.ANVIL);
        this.state = null;
        this.window = null;
        this.own = true;
        this.location = location;
    }

    @Override
    public org.bukkit.Location getLocation() { return own ? location : super.getLocation(); }

    /** state: 모루 결과를 정하는 순간의 값(그 밖의 이벤트면 null). */
    public CraftInventoryAnvil(org.domi.furnace.api.inventory.Inventory handle, EventInventories.AnvilState state) {
        this(handle, state, null);
    }

    public CraftInventoryAnvil(org.domi.furnace.api.inventory.Inventory handle, EventInventories.AnvilState state, Object window) {
        super(handle, org.bukkit.event.inventory.InventoryType.ANVIL, () -> null);
        this.state = state;
        this.window = window;
        this.own = false;
        this.location = null;
    }

    private EventInventories.AnvilState state(String what) {
        if (state == null) throw EventInventories.anvilUnknown(what);
        return state;
    }

    /** 열려 있는 서버 모루 창의 값(그런 창이 없으면 예외). */
    private int live(String what, int field) {
        Integer value = window == null ? null : org.domi.furnace.compat.nms.NmsChunks.bridge().anvilValueNow(window, field);
        if (value == null) throw EventInventories.anvilUnknown(what);
        return value;
    }

    private void liveSet(String what, int field, int value) {
        if (window == null || !org.domi.furnace.compat.nms.NmsChunks.bridge().anvilSetNow(window, field, value)) throw EventInventories.anvilUnknown(what);
    }

    @Override
    public String getRenameText() {
        if (own) return null;
        if (state != null) return state.renameText;
        live("AnvilInventory#getRenameText", ChunkInternals.ANVIL_COST);
        return org.domi.furnace.compat.nms.NmsChunks.bridge().anvilNameNow(window);
    }

    @Override
    public int getRepairCostAmount() { return own ? ownRepairCostAmount : live("AnvilInventory#getRepairCostAmount", ChunkInternals.ANVIL_MATERIAL_COUNT); }

    @Override
    public void setRepairCostAmount(int amount) {
        if (own) ownRepairCostAmount = amount;
        else liveSet("AnvilInventory#setRepairCostAmount", ChunkInternals.ANVIL_MATERIAL_COUNT, amount);
    }

    @Override
    public int getRepairCost() { return own ? ownRepairCost : state != null ? state.repairCost : live("AnvilInventory#getRepairCost", ChunkInternals.ANVIL_COST); }

    @Override
    public void setRepairCost(int levels) {
        if (own) ownRepairCost = levels;
        else if (state != null) state.repairCost = levels;
        else liveSet("AnvilInventory#setRepairCost", ChunkInternals.ANVIL_COST, levels);
    }

    @Override
    public int getMaximumRepairCost() {
        if (own) return ownMaximumRepairCost;
        if (state != null) return state.maximumRepairCost;
        return window == null ? EventInventories.AnvilState.MAX_REPAIR_COST : live("AnvilInventory#getMaximumRepairCost", ChunkInternals.ANVIL_MAXIMUM_COST);
    }

    @Override
    public void setMaximumRepairCost(int levels) {
        if (levels < 0) throw new IllegalArgumentException("Maximum repair cost must be positive (or 0)");
        if (own) ownMaximumRepairCost = levels;
        else if (state != null) state.maximumRepairCost = levels;
        else liveSet("AnvilInventory#setMaximumRepairCost", ChunkInternals.ANVIL_MAXIMUM_COST, levels);
    }

    /** Paper AnvilView#bypassesEnchantmentLevelRestriction. 열린 서버 모루 창이 없으면 거짓. */
    public boolean furnaceBypassesEnchantmentLevelRestriction() {
        Integer value = window == null ? null : org.domi.furnace.compat.nms.NmsChunks.bridge().anvilValueNow(window, ChunkInternals.ANVIL_BYPASS);
        return value != null && value != 0;
    }

    public void furnaceBypassEnchantmentLevelRestriction(boolean bypass) {
        liveSet("AnvilView#bypassEnchantmentLevelRestriction", ChunkInternals.ANVIL_BYPASS, bypass ? 1 : 0);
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
