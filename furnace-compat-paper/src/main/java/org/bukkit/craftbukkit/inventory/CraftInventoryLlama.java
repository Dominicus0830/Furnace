package org.bukkit.craftbukkit.inventory;

import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.LlamaInventory;

/** Paper CraftInventoryLlama. */
public class CraftInventoryLlama extends CraftInventoryAbstractHorse implements LlamaInventory {

    public CraftInventoryLlama(org.domi.furnace.api.inventory.Inventory handle, java.util.function.Supplier<InventoryHolder> holder) { super(handle, holder); }

    @Override
    public ItemStack getDecor() { return getItem(1); }

    @Override
    public void setDecor(ItemStack stack) { setItem(1, stack); }
}
