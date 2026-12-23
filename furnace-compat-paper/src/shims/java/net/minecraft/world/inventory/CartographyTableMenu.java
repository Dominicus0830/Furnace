package net.minecraft.world.inventory;

/** 지도 제작대 창. 서버가 연 창의 보기와 플러그인이 만든 창 모두 칸 순서가 바닐라와 같아 칸 번호로 읽는다. */
class CartographyTableMenu {

    public boolean canTakeItemForPickAll(net.minecraft.world.item.ItemStack stack, Slot slot) {
        return slot.container != getSlot(2).container;
    }

    public void furnaceView$removed(net.minecraft.world.entity.player.Player player) { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.CartographyTableMenu$removed(this, player); }

    public void furnaceView$setupResultSlot(net.minecraft.world.item.ItemStack map, net.minecraft.world.item.ItemStack extra, net.minecraft.world.item.ItemStack current) { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.CartographyTableMenu$furnaceMapResult(this, map, extra, current); }
}
