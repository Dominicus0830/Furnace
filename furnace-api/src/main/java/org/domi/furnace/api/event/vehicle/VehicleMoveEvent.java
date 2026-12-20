// 보트·광산 수레의 위치나 방향이 틱 동안 바뀌었을 때, 움직임 뒤(VehicleUpdateEvent 다음)에 그 엔티티를 가진 region 스레드에서 불린다(Paper VehicleMoveEvent).
// 광산 수레는 그 틱 시작 때와, 보트는 지난 틱 움직임 뒤와 견준다(보트는 첫 틱엔 안 불린다). 취소할 수 없다.
package org.domi.furnace.api.event.vehicle;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.world.Location;

public final class VehicleMoveEvent extends VehicleEvent {

    private final Location from;
    private final Location to;

    public VehicleMoveEvent(Entity vehicle, Location from, Location to) {
        super(vehicle);
        this.from = from;
        this.to = to;
    }

    public Location from() { return from; }

    public Location to() { return to; }
}
