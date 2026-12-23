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
}
