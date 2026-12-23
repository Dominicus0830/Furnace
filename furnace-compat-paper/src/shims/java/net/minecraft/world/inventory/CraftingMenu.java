package net.minecraft.world.inventory;

/** 제작대 창. 서버가 연 창의 보기와 플러그인이 만든 창 모두 칸 순서가 바닐라와 같아 칸 번호로 읽는다. */
class CraftingMenu {

    public int getGridWidth() { return 3; }

    public int getGridHeight() { return 3; }

    public boolean canTakeItemForPickAll(net.minecraft.world.item.ItemStack stack, Slot slot) {
        return slot.container != getSlot(0).container;
    }

    public void furnaceView$fillCraftSlotsStackedContents(net.minecraft.world.entity.player.StackedContents contents) {
        for (int i = 1; i <= 9; i++) contents.accountSimpleStack(getSlot(i).getItem());
    }

    public void furnaceView$clearCraftingContent() {
        for (int i = 0; i <= 9; i++) getSlot(i).set(net.minecraft.world.item.ItemStack.EMPTY);
    }

    /** 서버 창은 칸이 바뀔 때 스스로 결과를 다시 고른다. */
    public void furnaceView$finishPlacingRecipe(net.minecraft.world.item.crafting.RecipeHolder<?> recipe) {}

    public void furnaceView$removed(net.minecraft.world.entity.player.Player player) { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.CraftingMenu$removed(this, player); }
}
