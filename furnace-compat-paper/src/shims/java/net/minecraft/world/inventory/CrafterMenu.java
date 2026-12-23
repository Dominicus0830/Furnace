package net.minecraft.world.inventory;

/** 제작기 창. {@code furnaceView$…} 는 서버가 연 창의 보기에서 Paper 몸통 대신 돈다(플러그인이 만든 창은 Paper 몸통). */
class CrafterMenu {

    public void furnaceView$setSlotState(int slot, boolean enabled) { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.CrafterMenu$furnaceSetSlotState(this, slot, enabled); }

    public boolean furnaceView$isPowered() { return org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.CrafterMenu$furnaceIsPowered(this); }

    public boolean furnaceView$isSlotDisabled(int slot) { return org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.CrafterMenu$furnaceIsSlotDisabled(this, slot); }

    public void furnaceView$refreshRecipeResult() { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.CrafterMenu$furnaceRefreshRecipeResult(this); }

    public net.minecraft.world.Container furnaceView$getContainer() { return getSlot(0).container; }
}
