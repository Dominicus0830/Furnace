// 서버(전역) 틱이 끝날 때 전역 스레드에서 불린다(Paper ServerTickEndEvent). 구독자가 없으면 객체를 만들지 않는다.
package org.domi.furnace.api.event.server;

import org.domi.furnace.api.event.Event;

public final class ServerTickEndEvent extends Event {

    private final int tickNumber;
    private final double tickDurationMillis;
    private final long timeRemainingNanos;

    public ServerTickEndEvent(int tickNumber, double tickDurationMillis, long timeRemainingNanos) {
        this.tickNumber = tickNumber;
        this.tickDurationMillis = tickDurationMillis;
        this.timeRemainingNanos = timeRemainingNanos;
    }

    public int tickNumber() { return tickNumber; }

    /** 이 틱이 걸린 시간(ms). */
    public double tickDurationMillis() { return tickDurationMillis; }

    /** 틱 예산(50ms) 중 남은 시간(ns, 넘쳤으면 음수) — 이벤트를 만든 시각 기준. */
    public long timeRemainingNanos() { return timeRemainingNanos; }
}
