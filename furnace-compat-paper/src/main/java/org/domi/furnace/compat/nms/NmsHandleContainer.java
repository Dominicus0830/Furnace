package org.domi.furnace.compat.nms;

import java.util.List;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.bukkit.craftbukkit.inventory.CraftInventory;

/**
 * Bukkit 인벤토리를 NMS 컨테이너로 보인다({@code CraftInventory.getInventory()}). 칸은 그 인벤토리의 지금 값을 읽고 쓰며, {@code getItem} 이 준 스택을 고치면 그 칸이
 * 아직 같은 값일 때 되쓴다(바닐라는 칸이 스택 객체를 그대로 든다). 읽기·쓰기 스레드 규칙은 Bukkit 인벤토리와 같다.
 */
public class NmsHandleContainer implements Container {

    private final CraftInventory inventory;
    private final int offset, size;

    public NmsHandleContainer(CraftInventory inventory) { this(inventory, 0, inventory.getSize()); }

    /** 인벤토리의 offset 칸부터 size 칸만(결과 칸을 뺀 재료 칸 — Paper 는 결과와 재료가 다른 컨테이너다). */
    public NmsHandleContainer(CraftInventory inventory, int offset, int size) {
        this.inventory = inventory;
        this.offset = offset;
        this.size = size;
    }

    private boolean valid(int slot) { return slot >= 0 && slot < size; }

    private org.domi.furnace.api.item.ItemStack read(int slot) { return inventory.readSlot(offset + slot); }

    private void write(int slot, org.domi.furnace.api.item.ItemStack stack, String what) { inventory.writeSlot(offset + slot, stack, what); }

    private java.util.function.BiPredicate<org.domi.furnace.api.item.ItemStack, org.domi.furnace.api.item.ItemStack> writer(int slot) {
        return (expect, next) -> {
            if (!read(slot).equals(expect)) return false;
            write(slot, next, "Container#setItem");
            return true;
        };
    }

    @Override
    public int getContainerSize() { return size; }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < getContainerSize(); i++) if (!read(i).isEmpty()) return false;
        return true;
    }

    @Override
    public ItemStack getItem(int slot) { return valid(slot) ? ItemStack.liveContainerSlot(writer(slot), read(slot)) : ItemStack.EMPTY; }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (!valid(slot) || amount <= 0) return ItemStack.EMPTY;
        var now = read(slot);
        if (now.isEmpty()) return ItemStack.EMPTY;
        ItemStack stack = ItemStack.fromFurnace(now, now.amount());
        ItemStack taken = stack.split(amount);
        write(slot, stack.furnaceValue(), "Container#removeItem");
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (!valid(slot)) return ItemStack.EMPTY;
        var now = read(slot);
        if (now.isEmpty()) return ItemStack.EMPTY;
        write(slot, org.domi.furnace.api.item.ItemStack.EMPTY, "Container#removeItemNoUpdate");
        return ItemStack.fromFurnace(now, now.amount());
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (!valid(slot)) return;
        write(slot, stack.furnaceValue(), "Container#setItem");
        stack.furnaceBindLive(writer(slot));
    }

    @Override
    public void setChanged() {}

    @Override
    public boolean stillValid(Player player) { return true; }

    @Override
    public void clearContent() {
        for (int i = 0; i < getContainerSize(); i++) write(i, org.domi.furnace.api.item.ItemStack.EMPTY, "Container#clearContent");
    }

    @Override
    public List<ItemStack> getContents() {
        return NmsContainerList.of(this);
    }

    @Override
    public int getMaxStackSize() { return inventory.getMaxStackSize(); }

    @Override
    public void setMaxStackSize(int size) { inventory.setMaxStackSize(size); }

    /** 이 보기가 인벤토리 전체면 그 인벤토리의 종류, 일부 칸만 보이면 상자. */
    public org.bukkit.event.inventory.InventoryType furnaceType() {
        return offset == 0 && size == inventory.getSize() ? inventory.getType() : org.bukkit.event.inventory.InventoryType.CHEST;
    }

    @Override
    public org.bukkit.Location getLocation() { return inventory.getLocation(); }

    @Override
    public org.bukkit.inventory.InventoryHolder getOwner() { return inventory.getHolder(); }

    @Override
    public List<org.bukkit.entity.HumanEntity> getViewers() { return inventory.getViewers(); }

    @Override
    public void onOpen(org.bukkit.craftbukkit.entity.CraftHumanEntity who) {}

    @Override
    public void onClose(org.bukkit.craftbukkit.entity.CraftHumanEntity who) {}
}
