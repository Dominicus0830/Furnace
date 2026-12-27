package org.domi.furnace.compat.nms;

import java.util.List;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 모루·대장장이 창의 {@code resultSlots}: 그 창의 결과 칸(플레이어 인벤토리 바로 앞 칸)을 읽고 쓴다. */
public final class NmsResultSlots extends ResultContainer {

    private final Slot slot;

    private NmsResultSlots(Slot slot) { this.slot = slot; }

    /** 플레이어 인벤토리가 아닌 마지막 칸. 칸이 없는 창이면 값만 드는 빈 컨테이너. */
    public static ResultContainer of(List<Slot> slots) {
        for (int i = slots.size() - 1; i >= 0; i--) if (!(slots.get(i).container instanceof Inventory)) return new NmsResultSlots(slots.get(i));
        return new ResultContainer();
    }

    @Override public boolean isEmpty() { return getItem(0).isEmpty(); }

    /** 바닐라 ResultContainer 는 칸 번호와 상관없이 하나뿐인 결과 칸이다. */
    @Override public ItemStack getItem(int index) { return slot.container.getItem(slot.getContainerSlot()); }

    @Override public ItemStack removeItem(int index, int amount) { return removeItemNoUpdate(index); }

    @Override public ItemStack removeItemNoUpdate(int index) { return slot.container.removeItemNoUpdate(slot.getContainerSlot()); }

    @Override public void setItem(int index, ItemStack stack) { slot.container.setItem(slot.getContainerSlot(), stack); }

    @Override public void clearContent() { removeItemNoUpdate(0); }

    @Override public List<ItemStack> getContents() { return List.of(getItem(0)); }

    @Override public void setChanged() { slot.container.setChanged(); }
}
