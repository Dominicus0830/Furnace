package net.minecraft.world.inventory;

/** 베틀 창의 칸. 서버가 연 창의 보기와 플러그인이 만든 창 모두 칸 순서가 바닐라와 같아 칸 번호로 읽는다. */
class LoomMenu {

    public Slot getBannerSlot() { return getSlot(0); }

    public Slot getDyeSlot() { return getSlot(1); }

    public Slot getPatternSlot() { return getSlot(2); }

    public Slot getResultSlot() { return getSlot(3); }

    public boolean furnaceView$isValidPatternIndex(int index) { return index >= 0 && index < org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.LoomMenu$furnacePatternCount(this); }

    public void furnaceView$removed(net.minecraft.world.entity.player.Player player) { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.LoomMenu$removed(this, player); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public java.util.List furnaceView$getSelectablePatterns() { return org.domi.furnace.compat.nms.NmsMenuInner.loomPatterns(this); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public java.util.List furnaceView$getSelectablePatterns(net.minecraft.world.item.ItemStack stack) { return org.domi.furnace.compat.nms.NmsMenuInner.loomPatternsFor(this, stack); }

    public void furnaceView$setupResultSlot(net.minecraft.core.Holder<?> pattern) { org.domi.furnace.compat.nms.NmsMenuInner.loomResult(this, pattern); }

    public void furnaceView$registerUpdateListener(Runnable listener) { org.domi.furnace.compat.nms.NmsMenuInner.updateListener(this, listener); }
}
