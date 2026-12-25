package net.minecraft.world.inventory;

/** 제작대 창. 서버가 연 창의 보기와 플러그인이 만든 창 모두 칸 순서가 바닐라와 같아 칸 번호로 읽는다. */
class CraftingMenu {

    public Slot getResultSlot() { return getSlot(0); }

    public java.util.List<Slot> getInputGridSlots() { return slots.subList(1, 10); }

    /** 연 사람: 격자 뒤 칸들이 그 사람의 인벤토리다. */
    protected net.minecraft.world.entity.player.Player owner() { return ((net.minecraft.world.entity.player.Inventory) getSlot(10).container).player; }

    public RecipeBookType getRecipeBookType() { return RecipeBookType.CRAFTING; }

    public boolean canTakeItemForPickAll(net.minecraft.world.item.ItemStack stack, Slot slot) {
        return slot.container != getSlot(0).container;
    }

    /** 서버 창은 칸이 바뀔 때 스스로 결과를 다시 고른다. */
    public void furnaceView$finishPlacingRecipe(net.minecraft.server.level.ServerLevel level, net.minecraft.world.item.crafting.RecipeHolder<?> recipe) {}

    public void furnaceView$removed(net.minecraft.world.entity.player.Player player) { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.CraftingMenu$removed(this, player); }
}
