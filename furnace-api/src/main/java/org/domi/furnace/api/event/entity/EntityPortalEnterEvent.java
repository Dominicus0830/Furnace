// 엔티티(플레이어 포함)가 차원문 칸(지옥문, 엔드 포털, 엔드 관문)에 닿아 있는 틱마다 엔티티의 region 스레드에서 불린다(Paper EntityPortalEnterEvent).
// 취소하면 닿지 않은 것으로 쳐서 차원문 대기가 시작되거나 이어지지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.event.player.PlayerPortalEvent;
import org.domi.furnace.api.world.Location;

public final class EntityPortalEnterEvent extends EntityEvent implements Cancellable {

    private final Location location;
    private final PlayerPortalEvent.Cause cause;
    private boolean cancelled;

    public EntityPortalEnterEvent(Entity entity, Location location, PlayerPortalEvent.Cause cause) {
        super(entity);
        this.location = location;
        this.cause = cause;
    }

    /** 닿은 차원문 칸. */
    public Location location() { return location; }

    public PlayerPortalEvent.Cause cause() { return cause; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
