// 플레이어가 아닌 살아 있는 엔티티가 한 틱 동안 움직이거나 방향을 바꾼 뒤 엔티티의 region 스레드에서 불린다(Paper EntityMoveEvent). 플레이어는 PlayerMoveEvent 다.
// 취소하면 틱 시작의 자리로 돌아가고, to 를 바꾸면 그 자리로 간다(같은 월드). 엔티티마다 매 틱 불리므로 처리기는 가벼워야 한다.
// 구독자가 없으면 서버는 이 이벤트를 만들지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.Location;

public final class EntityMoveEvent extends EntityEvent implements Cancellable {

    private final Location from;
    private Location to;
    private boolean cancelled;

    public EntityMoveEvent(Entity entity, Location from, Location to) {
        super(entity);
        this.from = from;
        this.to = to;
    }

    /** 틱 시작의 자리. */
    public Location from() { return from; }

    /** 지금 자리. */
    public Location to() { return to; }

    public void to(Location to) { this.to = to; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
