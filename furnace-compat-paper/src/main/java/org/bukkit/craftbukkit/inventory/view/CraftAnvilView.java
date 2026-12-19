package org.bukkit.craftbukkit.inventory.view;

import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftInventoryAnvil;
import org.bukkit.craftbukkit.inventory.CraftInventoryView;
import org.bukkit.event.inventory.InventoryType;

/** 모루 창(Paper 와 같은 이름 — T-264). 비용·이름은 위쪽 모루 인벤토리가 안다(이벤트 모루는 PrepareAnvilEvent 안에서만, 플러그인 모루는 늘). */
public class CraftAnvilView extends CraftInventoryView implements org.bukkit.inventory.view.AnvilView {
    private final CraftInventoryAnvil top;

    public CraftAnvilView(CraftPlayer player, CraftInventoryAnvil top, String title, org.domi.furnace.api.item.ItemStack cursor) {
        super(player, top, InventoryType.ANVIL, title, cursor);
        this.top = top;
    }

    @Override
    public org.bukkit.inventory.AnvilInventory getTopInventory() { return top; }

    @Override
    public String getRenameText() { return top.getRenameText(); }

    @Override
    public int getRepairItemCountCost() { return top.getRepairCostAmount(); }

    @Override
    public int getRepairCost() { return top.getRepairCost(); }

    @Override
    public int getMaximumRepairCost() { return top.getMaximumRepairCost(); }

    @Override
    public void setRepairItemCountCost(int amount) { top.setRepairCostAmount(amount); }

    @Override
    public void setRepairCost(int cost) { top.setRepairCost(cost); }

    @Override
    public void setMaximumRepairCost(int levels) { top.setMaximumRepairCost(levels); }

    @Override
    public boolean bypassesEnchantmentLevelRestriction() { return top.furnaceBypassesEnchantmentLevelRestriction(); }

    @Override
    public void bypassEnchantmentLevelRestriction(boolean bypass) { top.furnaceBypassEnchantmentLevelRestriction(bypass); }
}
