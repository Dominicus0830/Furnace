package org.domi.furnace.compat.nms;

import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 창의 제작 칸(연속한 창 칸 first..first+w*h-1)을 {@code CraftingContainer} 로 보인다({@code InventoryMenu#getCraftSlots}, {@link NmsCraftSlots}). */
public final class NmsCraftingGrid implements CraftingContainer {

    private final net.minecraft.world.inventory.AbstractContainerMenu menu;
    private final int first, width, height;

    public NmsCraftingGrid(net.minecraft.world.inventory.AbstractContainerMenu menu, int first, int width, int height) {
        this.menu = menu;
        this.first = first;
        this.width = width;
        this.height = height;
    }

    private Slot slot(int i) { return menu.getSlot(first + i); }

    private boolean valid(int i) { return i >= 0 && i < width * height; }

    public int getWidth() { return width; }

    public int getHeight() { return height; }

    public List<ItemStack> getItems() { return getContents(); }

    @Override
    public void fillStackedContents(net.minecraft.world.entity.player.StackedItemContents contents) { for (ItemStack s : getItems()) contents.accountSimpleStack(s); }

    @Override
    public int getContainerSize() { return width * height; }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < width * height; i++) if (!slot(i).getItem().isEmpty()) return false;
        return true;
    }

    @Override
    public ItemStack getItem(int i) { return valid(i) ? slot(i).getItem() : ItemStack.EMPTY; }

    @Override
    public ItemStack removeItem(int i, int amount) {
        if (!valid(i) || amount <= 0) return ItemStack.EMPTY;
        ItemStack removed = slot(i).container.removeItem(slot(i).getContainerSlot(), amount);
        if (!removed.isEmpty()) changed();   // 바닐라 TransientCraftingContainer: 빼거나 넣으면 창에 알린다
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int i) { return valid(i) ? slot(i).container.removeItemNoUpdate(slot(i).getContainerSlot()) : ItemStack.EMPTY; }

    @Override
    public void setItem(int i, ItemStack stack) {
        if (!valid(i)) return;
        slot(i).container.setItem(slot(i).getContainerSlot(), stack);
        changed();
    }

    /** 서버가 연 제작대는 칸이 바뀔 때 스스로 결과를 다시 고른다. */
    private void changed() { if (menu instanceof InventoryMenu) menu.slotsChanged(this); }

    @Override
    public void setChanged() { }   // 바닐라 격자의 setChanged 는 아무 일도 하지 않는다

    @Override
    public boolean stillValid(Player player) { return true; }

    @Override
    public void clearContent() { for (int i = 0; i < width * height; i++) setItem(i, ItemStack.EMPTY); }

    @Override
    public List<ItemStack> getContents() {
        // Paper TransientCraftingContainer: 든 목록 그대로 — 목록에 쓰면 칸이 바뀌고 창에는 알리지 않는다
        return new NmsContainerList(width * height, this::getItem, (i, stack) -> slot(i).container.setItem(slot(i).getContainerSlot(), stack));
    }

    @Override
    public int getMaxStackSize() { return 99; }

    @Override
    public void setMaxStackSize(int size) { slot(0).container.setMaxStackSize(size); }

    @Override
    public org.bukkit.Location getLocation() { return slot(0).container.getLocation(); }

    @Override
    public org.bukkit.inventory.InventoryHolder getOwner() { return slot(0).container.getOwner(); }

    @Override
    public List<org.bukkit.entity.HumanEntity> getViewers() { return slot(0).container.getViewers(); }

    @Override
    public void onOpen(org.bukkit.craftbukkit.entity.CraftHumanEntity who) { slot(0).container.onOpen(who); }

    @Override
    public void onClose(org.bukkit.craftbukkit.entity.CraftHumanEntity who) { slot(0).container.onClose(who); }
}
