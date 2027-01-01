package org.bukkit.craftbukkit.inventory;

/** Lectern 창 인벤토리(Paper 와 같은 이름): NMS 컨테이너를 감싼다. */
public class CraftInventoryLectern extends CraftInventory implements org.bukkit.inventory.LecternInventory {

    public CraftInventoryLectern(org.domi.furnace.api.inventory.Inventory handle) {
        super(handle, org.bukkit.event.inventory.InventoryType.LECTERN, () -> null);
    }

    public CraftInventoryLectern(org.domi.furnace.api.inventory.Inventory handle, java.util.function.Supplier<org.bukkit.inventory.InventoryHolder> holder) {
        super(handle, org.bukkit.event.inventory.InventoryType.LECTERN, holder);
    }

    public CraftInventoryLectern(net.minecraft.world.Container inventory) {
        super(new org.domi.furnace.compat.nms.NmsContainerInventory(inventory), org.bukkit.event.inventory.InventoryType.LECTERN, inventory::getOwner);
    }

    @Override
    public org.bukkit.block.Lectern getHolder() { return (org.bukkit.block.Lectern) super.getHolder(); }
}
