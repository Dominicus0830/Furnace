// EntityEnterBlockEvent — 벌이 벌집·벌통에 들어가기 직전. 취소하면 들어가지 않고 400틱 동안 다시 들어가려 하지 않는다. 그 엔티티의 region 스레드에서 불린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class EntityEnterBlockEvent extends EntityEvent implements Cancellable {

    private final BlockPos block;
    private boolean cancelled;

    public EntityEnterBlockEvent(Entity entity, BlockPos block) {
        super(entity);
        this.block = block;
    }

    /** 들어갈 블록. */
    public BlockPos block() { return block; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
