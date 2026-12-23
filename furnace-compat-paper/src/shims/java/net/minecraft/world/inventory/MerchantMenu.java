package net.minecraft.world.inventory;

/** 거래 창. 서버가 연 창의 보기와 플러그인이 만든 창 모두 칸 순서가 바닐라와 같아 칸 번호로 읽는다. */
class MerchantMenu {

    public boolean canTakeItemForPickAll(net.minecraft.world.item.ItemStack stack, Slot slot) { return false; }

    public void furnaceView$tryMoveItems(int index) { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.MerchantMenu$tryMoveItems(this, index); }
}
