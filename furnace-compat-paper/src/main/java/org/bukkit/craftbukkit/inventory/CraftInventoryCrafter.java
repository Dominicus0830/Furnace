package org.bukkit.craftbukkit.inventory;

/** Crafter 창 인벤토리(Paper 와 같은 이름): NMS 컨테이너를 감싼다. */
public class CraftInventoryCrafter extends CraftResultInventory implements org.bukkit.inventory.CrafterInventory {

    public CraftInventoryCrafter(org.domi.furnace.api.inventory.Inventory handle) {
        super(handle, org.bukkit.event.inventory.InventoryType.CRAFTER, () -> null);
    }

    public CraftInventoryCrafter(net.minecraft.world.Container ingredients, net.minecraft.world.Container result) {
        super(new org.domi.furnace.compat.nms.NmsContainerInventory(ingredients, result), org.bukkit.event.inventory.InventoryType.CRAFTER, () -> null);
    }
}
