package org.bukkit.craftbukkit.inventory;

import org.bukkit.inventory.HorseInventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/** Paper CraftInventoryHorse. */
public class CraftInventoryHorse extends CraftInventoryAbstractHorse implements HorseInventory {

    public CraftInventoryHorse(org.domi.furnace.api.inventory.Inventory handle, java.util.function.Supplier<InventoryHolder> holder) { super(handle, holder); }

    @Override
    public ItemStack getArmor() { return getItem(1); }

    @Override
    public void setArmor(ItemStack stack) { setItem(1, stack); }
}
