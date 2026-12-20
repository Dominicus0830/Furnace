package org.bukkit.craftbukkit.inventory;

import org.bukkit.inventory.InventoryHolder;

/** 주크박스의 인벤토리(Paper 와 같은 이름): 칸 0 = 음반. */
public class CraftInventoryJukebox extends CraftInventory implements org.bukkit.inventory.JukeboxInventory {
    public CraftInventoryJukebox(org.domi.furnace.api.inventory.Inventory handle, java.util.function.Supplier<InventoryHolder> holder) {
        super(handle, org.bukkit.event.inventory.InventoryType.JUKEBOX, holder);
    }

    @Override
    public void setRecord(org.bukkit.inventory.ItemStack record) { setItem(0, record); }

    @Override
    public org.bukkit.inventory.ItemStack getRecord() { return getItem(0); }

    @Override
    public org.bukkit.block.Jukebox getHolder() { return super.getHolder() instanceof org.bukkit.block.Jukebox j ? j : null; }
}
