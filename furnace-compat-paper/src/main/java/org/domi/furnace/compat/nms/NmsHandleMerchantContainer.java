package org.domi.furnace.compat.nms;

import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.item.ItemStack;
import org.bukkit.craftbukkit.inventory.CraftInventory;

/**
 * 거래 창 Bukkit 인벤토리의 세 칸(지불 둘·결과)을 {@code MerchantContainer} 로 보인다(Paper {@code CraftInventoryMerchant#getInventory}). 결과 칸은 서버 거래
 * 창이 지불 칸이 바뀔 때 다시 셈한다. NMS 거래 하나({@code getActiveOffer})는 서버 거래 창에 짝 객체가 없어 거절한다.
 */
public final class NmsHandleMerchantContainer extends MerchantContainer {

    private final NmsHandleContainer slots;

    public NmsHandleMerchantContainer(CraftInventory inventory) {
        super((net.minecraft.world.item.trading.Merchant) null);
        this.slots = new NmsHandleContainer(inventory);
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

    public net.minecraft.world.item.trading.MerchantOffer getActiveOffer() { throw none("getActiveOffer"); }

    public int getFutureXp() { throw none("getFutureXp"); }

    private static UnsupportedNmsCall none(String name) {
        return new UnsupportedNmsCall("MerchantContainer#" + name, "the trade is worked out by the server trade window - use MerchantInventory#getSelectedRecipe");
    }
}
