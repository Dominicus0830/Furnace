// 보트·광산 수레가 틱을 끝낼 때마다(움직임 뒤) 그 엔티티를 가진 region 스레드에서 불린다(Paper VehicleUpdateEvent). 구독자가 없으면 아무 일도 안 한다.
package org.domi.furnace.api.event.vehicle;

import org.domi.furnace.api.entity.Entity;

public final class VehicleUpdateEvent extends VehicleEvent {

    public VehicleUpdateEvent(Entity vehicle) { super(vehicle); }
}
