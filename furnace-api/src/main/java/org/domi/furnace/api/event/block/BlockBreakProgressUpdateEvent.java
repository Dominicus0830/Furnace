// 블록을 부수는 금이 바뀔 때 그 칸의 region 스레드에서 불린다(Paper BlockBreakProgressUpdateEvent). 취소할 수 없다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.world.BlockPos;

public final class BlockBreakProgressUpdateEvent extends BlockEvent {

    private final float progress;
    private final Entity entity;

    public BlockBreakProgressUpdateEvent(String world, BlockPos pos, float progress, Entity entity) {
        super(world, pos);
        this.progress = progress;
        this.entity = entity;
    }

    /** 0.0~1.0. 그만 부수면 0 이 온다. */
    public float progress() { return progress; }

    public Entity entity() { return entity; }
}
