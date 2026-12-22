// region 틱이 시작될 때 그 region 스레드에서 불린다(Furnace 전용). 구독자가 없으면 객체를 만들지 않고 서버는 예전 길만 돈다.
// 차례: region 작업 큐·지연 작업(region 스케줄러) → 이 이벤트 → 월드 진행(예약 틱·청크·엔티티) → 플레이어 처리 → RegionTickEndEvent.
// region 마다 따로 불린다. 다른 region 이 동시에 같은 처리기를 부를 수 있으니 처리기가 공유하는 상태는 스레드 안전하게 둔다.
package org.domi.furnace.api.event.server;

import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.world.RegionTick;

public final class RegionTickStartEvent extends Event {

    private final RegionTick region;

    public RegionTickStartEvent(RegionTick region) { this.region = region; }

    /** 이 틱의 region(처리기 안에서만 쓴다). */
    public RegionTick region() { return region; }
}
