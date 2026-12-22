// 경작지의 습도(moisture)가 바뀌기 직전(물이 가까워 7 이 되거나 마르며 1 줄 때)에 그 블록의 region 스레드에서 불린다(Bukkit MoistureChangeEvent).
// 취소하면 습도가 그대로다. 마른 경작지가 흙으로 바뀌는 것은 BlockFadeEvent 다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;

public final class BlockMoistureChangeEvent extends BlockEvent implements Cancellable {

    private final BlockData oldData;
    private final BlockData newData;
    private boolean cancelled;

    public BlockMoistureChangeEvent(String world, BlockPos pos, BlockData oldData, BlockData newData) {
        super(world, pos);
        this.oldData = oldData;
        this.newData = newData;
    }

    public BlockData oldData() { return oldData; }

    /** 바뀔 경작지 상태. */
    public BlockData newData() { return newData; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
