// 보트나 광산 수레가 다른 엔티티나 플레이어와 부딪힌 순간 탈것의 region 스레드에서 불린다(Paper VehicleEntityCollisionEvent). 취소하면 서로 밀지 않고 수레에 태우지도 않는다.
package org.domi.furnace.api.event.vehicle;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class VehicleEntityCollisionEvent extends VehicleEvent implements Cancellable {

    private final Entity entity;
    private boolean cancelled;

    public VehicleEntityCollisionEvent(Entity vehicle, Entity entity) {
        super(vehicle);
        this.entity = entity;
    }

    /** 부딪힌 상대. */
    public Entity entity() { return entity; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
