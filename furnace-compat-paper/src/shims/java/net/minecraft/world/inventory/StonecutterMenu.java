package net.minecraft.world.inventory;

/** 석재 절단기 창. 서버가 연 창의 보기와 플러그인이 만든 창 모두 칸 순서가 바닐라와 같아 칸 번호로 읽는다. */
class StonecutterMenu {

    public boolean canTakeItemForPickAll(net.minecraft.world.item.ItemStack stack, Slot slot) {
        return slot.container != getSlot(1).container;
    }

    public boolean furnaceView$isValidRecipeIndex(int index) {
        return index >= 0 && index < (int) org.domi.furnace.compat.nms.NmsMenuCalls.call(this, "getNumRecipes");
    }

    public void furnaceView$removed(net.minecraft.world.entity.player.Player player) { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.StonecutterMenu$removed(this, player); }

    public void furnaceView$setupResultSlot() { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.StonecutterMenu$furnaceSetupResult(this); }

    /** 바닐라는 비었는지를 넘긴 스택으로, 레시피 찾기를 입력 칸으로 한다. */
    public void furnaceView$setupRecipeList(net.minecraft.world.Container container, net.minecraft.world.item.ItemStack stack) {
        org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.StonecutterMenu$furnaceRecipeList(this, stack.isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY : container.getItem(0));
    }

    public java.util.List furnaceView$getRecipes() { return org.domi.furnace.compat.nms.NmsMenuInner.recipes(this); }

    public void furnaceView$registerUpdateListener(Runnable listener) { org.domi.furnace.compat.nms.NmsMenuInner.updateListener(this, listener); }
}
