package net.minecraft.world.inventory;

/** 거래 창. 서버가 연 창의 보기와 플러그인이 만든 창 모두 칸 순서가 바닐라와 같아 칸 번호로 읽는다. */
class MerchantMenu {

    public boolean canTakeItemForPickAll(net.minecraft.world.item.ItemStack stack, Slot slot) { return false; }

    /** 서버가 연 거래 창의 Bukkit 보기. 플러그인이 만든 거래 창은 {@code UnsupportedNmsCall}. */
    public org.bukkit.craftbukkit.inventory.view.CraftMerchantView getBukkitView() {
        if (!furnaceServerView()) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("MerchantMenu#getBukkitView", "a merchant menu a plugin created is not a window of the server");
        }
        return (org.bukkit.craftbukkit.inventory.view.CraftMerchantView) furnaceServerBukkitView(org.bukkit.craftbukkit.inventory.view.CraftMerchantView.class);
    }

    /** 거래 소리는 서버 창이 스스로 낸다(Paper 의 서버 쪽 호출도 들리는 효과가 없다). */
    public void furnaceView$playTradeSound() {}

    public net.minecraft.world.item.trading.MerchantOffers furnaceView$getOffers() {
        return (net.minecraft.world.item.trading.MerchantOffers) org.domi.furnace.compat.nms.NmsMenuInner.offers(this);
    }

    public void furnaceView$moveFromInventoryToPaymentSlot(int slot, net.minecraft.world.item.trading.ItemCost cost) {
        org.domi.furnace.compat.nms.NmsMenuInner.payment(this, slot, cost);
    }

    public void furnaceView$tryMoveItems(int index) { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.MerchantMenu$tryMoveItems(this, index); }

    public void furnaceView$removed(net.minecraft.world.entity.player.Player player) { org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.MerchantMenu$removed(this, player); }

    /** 상인의 overrideOffers 로 넘기는데 주민·떠돌이 상인·플러그인 상인 모두 빈 몸통이다 — 거래를 바꾸려면 getOffers() 의 목록을 고친다. */
    public void furnaceView$setOffers(net.minecraft.world.item.trading.MerchantOffers offers) {}
}
