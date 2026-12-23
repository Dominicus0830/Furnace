// 흐르는 액체의 양이 다시 계산돼 바뀌기 직전에 불린다(Paper FluidLevelChangeEvent). 취소하면 그대로 둔다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;

public final class FluidLevelChangeEvent extends BlockEvent implements Cancellable {

    private BlockData newData;
    private boolean cancelled;

    public FluidLevelChangeEvent(String world, BlockPos pos, BlockData newData) {
        super(world, pos);
        this.newData = newData;
    }

    public BlockData newData() { return newData; }

    public void setNewData(BlockData newData) { this.newData = java.util.Objects.requireNonNull(newData, "newData"); }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
