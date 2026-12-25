package org.domi.furnace.compat.nms;

import java.util.List;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import org.bukkit.craftbukkit.inventory.CraftInventory;

/** 제작 창 Bukkit 인벤토리의 격자(결과 칸 0 을 뺀 칸)를 {@code CraftingContainer} 로 보인다(Paper {@code CraftInventoryCrafting#getInventory}). */
public final class NmsHandleCraftingContainer extends NmsHandleContainer implements CraftingContainer {

    private final int side;

    public NmsHandleCraftingContainer(CraftInventory inventory) {
        super(inventory, 1, inventory.getSize() - 1);
        this.side = inventory.getSize() - 1 >= 9 ? 3 : 2;
    }

    public int getWidth() { return side; }

    public int getHeight() { return side; }

    public List<ItemStack> getItems() { return getContents(); }

    @Override
    public void fillStackedContents(net.minecraft.world.entity.player.StackedItemContents contents) { for (ItemStack s : getItems()) contents.accountSimpleStack(s); }
}
