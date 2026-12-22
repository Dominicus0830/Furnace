// 금고가 보여 주는 아이템을 바꾸기 직전에 불린다(Paper VaultDisplayItemEvent). 취소하면 그대로 둔다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class VaultDisplayItemEvent extends BlockEvent implements Cancellable {

    private ItemStack item;
    private boolean cancelled;

    public VaultDisplayItemEvent(String world, BlockPos pos, ItemStack item) {
        super(world, pos);
        this.item = item;
    }

    public ItemStack item() { return item; }

    public void setItem(ItemStack item) { this.item = java.util.Objects.requireNonNull(item, "item"); }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
