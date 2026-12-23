package org.bukkit.craftbukkit.inventory;

/** Loom 창 인벤토리(Paper 와 같은 이름): NMS 컨테이너를 감싼다. */
public class CraftInventoryLoom extends CraftResultInventory implements org.bukkit.inventory.LoomInventory {

    public CraftInventoryLoom(org.domi.furnace.api.inventory.Inventory handle) {
        super(handle, org.bukkit.event.inventory.InventoryType.LOOM, () -> null);
    }

    public CraftInventoryLoom(net.minecraft.world.Container ingredients, net.minecraft.world.Container result) {
        super(new org.domi.furnace.compat.nms.NmsContainerInventory(ingredients, result), org.bukkit.event.inventory.InventoryType.LOOM, () -> null);
    }
}
