package org.bukkit.craftbukkit.inventory.view;

import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftInventoryMerchant;
import org.bukkit.craftbukkit.inventory.CraftInventoryView;
import org.bukkit.event.inventory.InventoryType;

/** 거래 창(Paper CraftMerchantView). */
public class CraftMerchantView extends CraftInventoryView implements org.bukkit.inventory.view.MerchantView {
    private final CraftInventoryMerchant top;

    public CraftMerchantView(CraftPlayer player, CraftInventoryMerchant top, String title, org.domi.furnace.api.item.ItemStack cursor) {
        super(player, top, InventoryType.MERCHANT, title, cursor);
        this.top = top;
    }

    @Override
    public org.bukkit.inventory.MerchantInventory getTopInventory() { return top; }

    @Override
    public org.bukkit.inventory.Merchant getMerchant() { return top.getMerchant(); }
}
