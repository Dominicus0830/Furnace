// 바닐라 ContainerListener — 슬롯 내용이 바뀔 때(서버 플레이어는 inventory_changed 발전 과제용).
package org.domi.furnace.server.menu;

import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.inventory.ContainerListener")
public interface MenuListener {

    void slotChanged(AbstractContainerMenu menu, int slotIndex, ItemStack stack);

    /** 바뀌기 전 내용까지 아는 판(Paper ContainerListener.slotChanged 4인자). */
    default void slotChanged(AbstractContainerMenu menu, int slotIndex, ItemStack before, ItemStack stack) { slotChanged(menu, slotIndex, stack); }

    default void dataChanged(AbstractContainerMenu menu, int dataIndex, int value) { }
}
