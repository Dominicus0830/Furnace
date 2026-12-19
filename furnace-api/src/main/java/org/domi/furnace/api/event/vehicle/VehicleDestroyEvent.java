// 보트·광산 수레가 부서지기 직전(피해가 쌓여 40 을 넘거나 창조 모드가 때릴 때) 그 엔티티를 가진 region 스레드에서 불린다.
// 취소하면 부서지지 않고 피해량이 40 으로 고정된다(Paper VehicleDestroyEvent).
package org.domi.furnace.api.event.vehicle;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class VehicleDestroyEvent extends VehicleEvent implements Cancellable {

    private final Entity attacker;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    /** @param attacker 부순 엔티티(없으면 null) */
    public VehicleDestroyEvent(Entity vehicle, Entity attacker) {
        super(vehicle);
        this.attacker = attacker;
    }

    public Entity attacker() { return attacker; }
}
