package org.domi.furnace.compat.nms;

import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.item.ItemStack;
import org.bukkit.craftbukkit.inventory.CraftInventoryMerchant;

/**
 * 거래 창 Bukkit 인벤토리의 세 칸(지불 둘·결과)을 {@code MerchantContainer} 로 보인다(Paper {@code CraftInventoryMerchant#getInventory}). 결과 칸은 서버 거래
 * 창이 지불 칸이 바뀔 때 다시 셈한다. 지금 맞는 거래({@code getActiveOffer})는 서버 거래 창이 고른 번호의 NMS 거래다.
 */
public final class NmsHandleMerchantContainer extends MerchantContainer implements NmsBoundView {

    private final NmsHandleContainer slots;
    private final CraftInventoryMerchant trades;

    public NmsHandleMerchantContainer(CraftInventoryMerchant inventory) {
        super((net.minecraft.world.item.trading.Merchant) null);
        this.slots = new NmsHandleContainer(inventory);
        this.trades = inventory;
    }

    @Override public int getContainerSize() { return slots.getContainerSize(); }

    @Override public boolean isEmpty() { return slots.isEmpty(); }

    @Override public ItemStack getItem(int slot) { return slots.getItem(slot); }

    @Override public ItemStack removeItem(int slot, int amount) { return slots.removeItem(slot, amount); }

    @Override public ItemStack removeItemNoUpdate(int slot) { return slots.removeItemNoUpdate(slot); }

    @Override public void setItem(int slot, ItemStack stack) { slots.setItem(slot, stack); }

    @Override public void setChanged() {}

    @Override public boolean stillValid(Player player) { return slots.stillValid(player); }

    @Override public void clearContent() { slots.clearContent(); }

    @Override public List<ItemStack> getContents() { return slots.getContents(); }

    @Override public int getMaxStackSize() { return slots.getMaxStackSize(); }

    @Override public void setMaxStackSize(int size) { slots.setMaxStackSize(size); }

    @Override public org.bukkit.Location getLocation() { return slots.getLocation(); }

    @Override public org.bukkit.inventory.InventoryHolder getOwner() { return slots.getOwner(); }

    @Override public List<org.bukkit.entity.HumanEntity> getViewers() { return slots.getViewers(); }

    @Override public void onOpen(org.bukkit.craftbukkit.entity.CraftHumanEntity who) {}

    @Override public void onClose(org.bukkit.craftbukkit.entity.CraftHumanEntity who) {}

    /** 서버 거래 창이 셈한다. */
    public void updateSellItem() {}

    public net.minecraft.world.item.trading.MerchantOffer getActiveOffer() {
        int i = trades.furnaceActiveIndex();
        if (i < 0) return null;
        var offers = offers();
        return i < offers.size() ? offers.get(i) : null;
    }

    private net.minecraft.world.item.trading.MerchantOffers offers() {
        var m = trades.getMerchant();
        if (m instanceof org.bukkit.craftbukkit.inventory.CraftMerchantCustom c) return c.furnaceOffers().view();
        return ((net.minecraft.world.item.trading.Merchant) ((org.bukkit.craftbukkit.entity.CraftEntity) m).getHandle()).getOffers();
    }

    public int getFutureXp() {
        var offer = getActiveOffer();
        return offer == null || offer.getUses() >= offer.getMaxUses() ? 0 : offer.getXp();   // 바닐라: 다 팔린 거래면 0
    }

    // 묶인 필드(selectionHint)

    @Override public boolean furnaceBound() { return trades != null; }

    @Override
    public Object furnaceBoundField(String key) {
        if (key.equals("MerchantContainer#selectionHint")) return trades.getSelectedRecipeIndex();
        throw none(key);
    }

    @Override public void furnaceSetBoundField(String key, Object value) { throw none(key); }

    private static UnsupportedNmsCall none(String name) {
        return new UnsupportedNmsCall(name, "the player picks the trade of a server trade window");
    }
}
