package org.domi.furnace.compat.nms;

import java.util.List;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;

/**
 * 필드 리다이렉트 {@code AbstractCraftingMenu.craftSlots}·{@code resultSlots}. 플러그인이 만든 제작대는 Paper 컨테이너를 그대로 쓰고(칸이 그 컨테이너를
 * 가리킨다), 서버가 연 창의 보기와 인벤토리 창은 이미 있는 창 칸(0 결과, 1.. 격자)을 비추는 하위 클래스를 준다.
 */
public final class NmsCraftSlots {

    private NmsCraftSlots() {}

    public static TransientCraftingContainer craftSlots(AbstractCraftingMenu menu) { return menu.furnaceCraftSlots(); }

    public static ResultContainer resultSlots(AbstractCraftingMenu menu) { return menu.furnaceResultSlots(); }

    private static boolean overSlots(AbstractCraftingMenu menu) { return menu instanceof InventoryMenu || menu.furnaceServerView(); }

    public static TransientCraftingContainer craft(AbstractCraftingMenu menu, Player player) {
        int w = menu.getGridWidth(), h = menu.getGridHeight();
        return overSlots(menu) ? new Craft(menu, w, h, player) : new TransientCraftingContainer(menu, w, h, player);
    }

    public static ResultContainer result(AbstractCraftingMenu menu) { return overSlots(menu) ? new Result(menu) : new ResultContainer(); }

    private static final class Craft extends TransientCraftingContainer {

        private final NmsCraftingGrid grid;

        Craft(AbstractCraftingMenu menu, int width, int height, Player player) {
            super(menu, width, height, player);
            this.grid = new NmsCraftingGrid(menu, 1, width, height);
        }

        @Override public int getContainerSize() { return grid.getContainerSize(); }

        @Override public boolean isEmpty() { return grid.isEmpty(); }

        @Override public ItemStack getItem(int slot) { return grid.getItem(slot); }

        @Override public List<ItemStack> getItems() { return List.copyOf(grid.getItems()); }

        @Override public List<ItemStack> getContents() { return grid.getContents(); }

        @Override public ItemStack removeItem(int slot, int amount) { return grid.removeItem(slot, amount); }

        @Override public ItemStack removeItemNoUpdate(int slot) { return grid.removeItemNoUpdate(slot); }

        @Override public void setItem(int slot, ItemStack stack) { grid.setItem(slot, stack); }

        /** Paper 처럼 창에 알리지 않고 비운다. */
        @Override public void clearContent() { grid.getContents().replaceAll(s -> ItemStack.EMPTY); }

        @Override public void fillStackedContents(net.minecraft.world.entity.player.StackedItemContents contents) { grid.fillStackedContents(contents); }

        @Override public int getMaxStackSize() { return grid.getMaxStackSize(); }

        @Override public void setMaxStackSize(int size) { grid.setMaxStackSize(size); }

        @Override public org.bukkit.Location getLocation() { return grid.getLocation(); }

        @Override public org.bukkit.inventory.InventoryHolder getOwner() { return grid.getOwner(); }

        @Override public List<org.bukkit.entity.HumanEntity> getViewers() { return grid.getViewers(); }

        @Override public void onOpen(org.bukkit.craftbukkit.entity.CraftHumanEntity who) { grid.onOpen(who); }

        @Override public void onClose(org.bukkit.craftbukkit.entity.CraftHumanEntity who) { grid.onClose(who); }
    }

    private static final class Result extends ResultContainer {

        private final AbstractCraftingMenu menu;

        Result(AbstractCraftingMenu menu) { this.menu = menu; }

        private Container slot() { return menu.getSlot(0).container; }

        private int at() { return menu.getSlot(0).getContainerSlot(); }

        @Override public boolean isEmpty() { return getItem(0).isEmpty(); }

        @Override public ItemStack getItem(int slot) { return slot().getItem(at()); }

        @Override public ItemStack removeItem(int slot, int amount) { return removeItemNoUpdate(slot); }

        @Override public ItemStack removeItemNoUpdate(int slot) { return slot().removeItemNoUpdate(at()); }

        @Override public void setItem(int slot, ItemStack stack) { slot().setItem(at(), stack); }

        @Override public void clearContent() { setItem(0, ItemStack.EMPTY); }

        @Override public List<ItemStack> getContents() { return new NmsContainerList(1, this::getItem, this::setItem); }
    }
}
