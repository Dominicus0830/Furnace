package net.minecraft.world.inventory;

/** 제작대 창. 서버가 연 창의 보기와 플러그인이 만든 창 모두 칸 순서가 바닐라와 같아 칸 번호로 읽는다. */
class CraftingMenu {

    public int getGridWidth() { return 3; }

    public int getGridHeight() { return 3; }

    public boolean canTakeItemForPickAll(net.minecraft.world.item.ItemStack stack, Slot slot) {
        return slot.container != getSlot(0).container;
    }
}
