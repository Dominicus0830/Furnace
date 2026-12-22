// 승객이 타고 있어 개체·플레이어의 플러그인 텔레포트가 거절되기 직전에 불린다. 개체는 그 개체를 가진 region 스레드에서, 플레이어는 PlayerTeleportEvent 처럼 텔레포트를
// 부른 스레드에서(승객을 내리려면 그 플레이어의 region 스레드여야 한다)(Bukkit/Paper 에는 없다 — Paper 는 아무것도 알리지 않는다).
// 처리기가 승객을 내리거나 setRetainPassengers(true) 를 부르면 텔레포트가 이어지고 EntityTeleportEvent(플레이어는 PlayerTeleportEvent)가 뒤따른다. 승객을 데리고는 같은 월드 안에서만 간다.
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
