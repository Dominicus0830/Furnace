package net.minecraft.world.inventory;

/** 대장장이 작업대 창. 서버가 연 창의 보기와 플러그인이 만든 창 모두 칸 순서가 바닐라와 같아 칸 번호로 읽는다. */
class SmithingMenu {

    public boolean canTakeItemForPickAll(net.minecraft.world.item.ItemStack stack, Slot slot) {
        return slot.container != getSlot(3).container;
    }

    /** 플러그인이 만든 대장장이 작업대는 없다(생성자가 거절) — 서버가 연 창의 보기만 있다. */
    public org.bukkit.craftbukkit.inventory.CraftInventoryView getBukkitView() {
        return (org.bukkit.craftbukkit.inventory.CraftInventoryView) furnaceServerBukkitView(org.bukkit.craftbukkit.inventory.CraftInventoryView.class);
    }

    public java.util.OptionalInt furnaceView$findSlotToQuickMoveTo(net.minecraft.world.item.ItemStack stack) {
        int slot = org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.SmithingMenu$furnaceFirstFree(this, stack);
        return slot < 0 ? java.util.OptionalInt.empty() : java.util.OptionalInt.of(slot);
    }
}
