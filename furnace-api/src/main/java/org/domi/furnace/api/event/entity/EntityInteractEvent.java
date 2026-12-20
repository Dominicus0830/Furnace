// 플레이어가 아닌 엔티티가 블록을 밟아 작동시킬 때(압력판 위에 올라섬) 그 블록을 가진 region 스레드에서 불린다(Paper EntityInteractEvent).
// 취소하면 그 엔티티는 압력판을 누르지 않은 것으로 센다. 플레이어가 밟을 때는 PlayerInteractEvent(PHYSICAL).
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class EntityInteractEvent extends EntityEvent implements Cancellable {

    private final String world;
    private final BlockPos block;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public EntityInteractEvent(Entity entity, String world, BlockPos block) {
        super(entity);
        this.world = world;
        this.block = block;
    }

    public String world() { return world; }

    /** 밟힌 블록. */
    public BlockPos block() { return block; }
}
