package org.bukkit.craftbukkit.inventory;

/** 지도 제작대(Paper 와 같은 이름). */
public class CraftInventoryCartography extends CraftResultInventory implements org.bukkit.inventory.CartographyInventory {
    public CraftInventoryCartography(org.domi.furnace.api.inventory.Inventory handle) {
        super(handle, org.bukkit.event.inventory.InventoryType.CARTOGRAPHY, () -> null);
    }
}
