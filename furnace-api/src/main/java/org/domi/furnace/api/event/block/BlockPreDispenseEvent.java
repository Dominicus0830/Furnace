// 발사기·공급기가 고른 칸의 아이템을 내보내기 직전(발사 동작이 있는 아이템일 때, 공급기는 앞에 용기가 없을 때만) 그 칸 region 스레드에서 불린다(Paper BlockPreDispenseEvent).
// 취소하면 아무것도 내보내지 않는다(실패 소리도 없다).
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class BlockPreDispenseEvent extends BlockEvent implements Cancellable {

    private final ItemStack item;
    private final int slot;
    private boolean cancelled;

    public BlockPreDispenseEvent(String world, BlockPos pos, ItemStack item, int slot) {
        super(world, pos);
        this.item = item;
        this.slot = slot;
    }

    /** 내보낼 칸의 아이템. */
    public ItemStack item() { return item; }

    /** 발사기 안의 칸 번호. */
    public int slot() { return slot; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
