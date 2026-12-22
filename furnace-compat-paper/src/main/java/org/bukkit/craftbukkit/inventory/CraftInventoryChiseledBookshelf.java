package org.bukkit.craftbukkit.inventory;

/** 조각된 책장의 인벤토리(Paper 와 같은 이름). */
public class CraftInventoryChiseledBookshelf extends CraftInventory implements org.bukkit.inventory.ChiseledBookshelfInventory {
    public CraftInventoryChiseledBookshelf(org.domi.furnace.api.inventory.Inventory handle,
            java.util.function.Supplier<org.bukkit.inventory.InventoryHolder> holder) {
        super(handle, org.bukkit.event.inventory.InventoryType.CHISELED_BOOKSHELF, holder);
    }

    @Override
    public org.bukkit.block.ChiseledBookshelf getHolder() {
        return super.getHolder() instanceof org.bukkit.block.ChiseledBookshelf shelf ? shelf : null;
    }
}
