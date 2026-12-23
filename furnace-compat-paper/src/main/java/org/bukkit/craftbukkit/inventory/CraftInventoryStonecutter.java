package org.bukkit.craftbukkit.inventory;

/** Stonecutter 창 인벤토리(Paper 와 같은 이름): NMS 컨테이너를 감싼다. */
public class CraftInventoryStonecutter extends CraftResultInventory implements org.bukkit.inventory.StonecutterInventory {

    public CraftInventoryStonecutter(org.domi.furnace.api.inventory.Inventory handle) {
        super(handle, org.bukkit.event.inventory.InventoryType.STONECUTTER, () -> null);
    }

    public CraftInventoryStonecutter(net.minecraft.world.Container ingredients, net.minecraft.world.Container result) {
        super(new org.domi.furnace.compat.nms.NmsContainerInventory(ingredients, result), org.bukkit.event.inventory.InventoryType.STONECUTTER, () -> null);
    }
}
