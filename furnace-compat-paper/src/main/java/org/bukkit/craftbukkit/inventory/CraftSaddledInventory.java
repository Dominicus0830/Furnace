package org.bukkit.craftbukkit.inventory;

import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.SaddledHorseInventory;

/** Paper CraftSaddledInventory — 안장 칸(0)이 있는 말 계열 인벤토리(말 갑옷 칸 1 은 CraftInventoryHorse). */
public class CraftSaddledInventory extends CraftInventoryAbstractHorse implements SaddledHorseInventory {

    public CraftSaddledInventory(org.domi.furnace.api.inventory.Inventory handle, java.util.function.Supplier<InventoryHolder> holder) { super(handle, holder); }

    @Override
    public ItemStack getSaddle() { return getItem(0); }

    @Override
    public void setSaddle(ItemStack stack) { setItem(0, stack); }
}
