package net.minecraft.world.inventory;

/** 창의 듣는 이. 네 인자 판의 기본 몸통은 Paper 처럼 세 인자 판을 부른다. */
interface ContainerListener {

    default void slotChanged(AbstractContainerMenu handler, int slotId, net.minecraft.world.item.ItemStack oldStack, net.minecraft.world.item.ItemStack stack) {
        slotChanged(handler, slotId, stack);
    }
}
