package org.bukkit.craftbukkit.inventory;

/** Beacon 창 인벤토리(Paper 와 같은 이름): NMS 컨테이너를 감싼다. */
public class CraftInventoryBeacon extends CraftInventory implements org.bukkit.inventory.BeaconInventory {

    public CraftInventoryBeacon(org.domi.furnace.api.inventory.Inventory handle) {
        super(handle, org.bukkit.event.inventory.InventoryType.BEACON, () -> null);
    }

    public CraftInventoryBeacon(net.minecraft.world.Container inventory) {
        super(new org.domi.furnace.compat.nms.NmsContainerInventory(inventory), org.bukkit.event.inventory.InventoryType.BEACON, inventory::getOwner);
    }

    @Override
    public void setItem(org.bukkit.inventory.ItemStack item) { setItem(0, item); }

    @Override
    public org.bukkit.inventory.ItemStack getItem() { return getItem(0); }
}
