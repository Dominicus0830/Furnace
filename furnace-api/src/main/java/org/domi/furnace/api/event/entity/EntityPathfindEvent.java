// 몹이 새 길을 찾기 직전에 목적지마다 한 번 몹의 region 스레드에서 불린다(Paper EntityPathfindEvent). 취소하면 그 목적지를 빼고, 남은 목적지가 없으면 길을 찾지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.Location;

public final class EntityPathfindEvent extends EntityEvent implements Cancellable {

    private final Location target;
    private final Entity targetEntity;
    private boolean cancelled;

    public EntityPathfindEvent(Entity entity, Location target, Entity targetEntity) {
        super(entity);
        this.target = target;
        this.targetEntity = targetEntity;
    }

    /** 가려는 칸. */
    public Location target() { return target; }

    /** 따라가는 엔티티. 자리를 향해 가면 null. */
    public Entity targetEntity() { return targetEntity; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
