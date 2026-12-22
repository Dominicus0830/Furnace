// 승객이 타고 있어 개체 텔레포트가 거절되기 직전에, 그 개체를 가진 region 스레드에서 불린다(Bukkit/Paper 에는 없다 — Paper 는 아무것도 알리지 않는다).
// 처리기가 승객을 내리거나 setRetainPassengers(true) 를 부르면 텔레포트가 이어지고 EntityTeleportEvent 가 뒤따른다. 승객을 데리고는 같은 월드 안에서만 간다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.world.Location;

public final class EntityTeleportBlockedEvent extends EntityEvent {

    private final Location to;
    private boolean retainPassengers;

    public EntityTeleportBlockedEvent(Entity entity, Location to) {
        super(entity);
        this.to = to;
    }

    public Location to() { return to; }

    public boolean retainPassengers() { return retainPassengers; }

    public void setRetainPassengers(boolean retainPassengers) { this.retainPassengers = retainPassengers; }
}
