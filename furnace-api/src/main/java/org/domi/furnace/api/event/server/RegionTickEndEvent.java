// region 틱 본문이 끝날 때 그 region 스레드에서 불린다(Furnace 전용). 구독자가 없으면 객체를 만들지 않는다.
// 플레이어 처리·자동 저장 걸음까지 끝난 뒤다. 처리기에서 바꾼 것은 다음 틱에 방송된다.
package org.domi.furnace.api.event.server;

import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.world.RegionTick;

public final class RegionTickEndEvent extends Event {

    private final RegionTick region;
    private final long tickNanos;

    public RegionTickEndEvent(RegionTick region, long tickNanos) {
        this.region = region;
        this.tickNanos = tickNanos;
    }

    /** 이 틱의 region(처리기 안에서만 쓴다). */
    public RegionTick region() { return region; }

    /** 이번 틱 본문(시작 이벤트 처리기 포함)이 걸린 시간(ns). 작업 큐를 비운 시간은 들지 않는다. */
    public long tickNanos() { return tickNanos; }
}
