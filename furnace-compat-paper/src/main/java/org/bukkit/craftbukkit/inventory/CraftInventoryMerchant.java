// 거래 창의 위쪽 인벤토리(Paper CraftInventoryMerchant): 지불 칸 둘과 결과 칸, 지금 고른 거래 번호와 지불 칸에 맞는 거래.
package org.bukkit.craftbukkit.inventory;

import java.util.function.IntSupplier;
import java.util.function.Supplier;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.MerchantRecipe;

public class CraftInventoryMerchant extends CraftInventory implements MerchantInventory {

    private final Supplier<Merchant> merchant;
    private final IntSupplier selected;
    private final IntSupplier active;

    /** handle 은 칸 3개, selected 는 마지막으로 고른 거래 번호, active 는 지불 칸에 맞는 거래 번호(없으면 -1). */
    public CraftInventoryMerchant(org.domi.furnace.api.inventory.Inventory handle, Supplier<InventoryHolder> holder, Supplier<Merchant> merchant,
            IntSupplier selected, IntSupplier active) {
        super(handle, InventoryType.MERCHANT, holder);
        this.merchant = merchant;
        this.selected = selected;
        this.active = active;
    }

    private net.minecraft.world.inventory.MerchantContainer slots;

    @Override
    public net.minecraft.world.inventory.MerchantContainer getInventory() {
        if (slots == null) slots = new org.domi.furnace.compat.nms.NmsHandleMerchantContainer(this);
        return slots;
    }

    @Override
    public int getSelectedRecipeIndex() { return selected.getAsInt(); }

    @Override
    public MerchantRecipe getSelectedRecipe() {
        int i = active.getAsInt();
        return i < 0 ? null : merchant.get().getRecipe(i);
    }

    @Override
    public Merchant getMerchant() { return merchant.get(); }
}
