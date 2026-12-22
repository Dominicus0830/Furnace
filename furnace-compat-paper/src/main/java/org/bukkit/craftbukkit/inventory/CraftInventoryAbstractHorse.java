package org.bukkit.craftbukkit.inventory;

import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.AbstractHorseInventory;
import org.bukkit.inventory.InventoryHolder;

/** Paper CraftInventoryAbstractHorse — 0 안장, 1 몸통 갑옷(라마는 치장), 2.. 상자 칸(바닐라 HorseInventoryMenu 차례). */
public class CraftInventoryAbstractHorse extends CraftInventory implements AbstractHorseInventory {

    public CraftInventoryAbstractHorse(org.domi.furnace.api.inventory.Inventory handle, java.util.function.Supplier<InventoryHolder> holder) {
        super(handle, InventoryType.CHEST, holder);
    }

    @Override
    public org.bukkit.inventory.ItemStack getSaddle() { return getItem(0); }

    @Override
    public void setSaddle(org.bukkit.inventory.ItemStack stack) { setItem(0, stack); }
}
