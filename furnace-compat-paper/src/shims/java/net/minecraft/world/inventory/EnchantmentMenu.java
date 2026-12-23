package net.minecraft.world.inventory;

/** 마법 부여대 창. 서버가 연 창의 보기와 플러그인이 만든 창 모두 칸 순서가 바닐라와 같아 칸 번호로 읽는다. */
class EnchantmentMenu {

    public int getGoldCount() { return getSlot(1).getItem().getCount(); }

    public void furnaceView$setEnchantmentSeed(int seed) { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.EnchantmentMenu$setEnchantmentSeed(this, seed); }

    public void furnaceView$removed(net.minecraft.world.entity.player.Player player) { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.EnchantmentMenu$removed(this, player); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public java.util.List furnaceView$getEnchantmentList(net.minecraft.core.RegistryAccess registries, net.minecraft.world.item.ItemStack stack, int slot, int cost) {
        return new java.util.ArrayList(org.domi.furnace.compat.nms.NmsMenuInner.enchantments(this, stack, slot, cost));   // Paper 는 고칠 수 있는 목록
    }
}
