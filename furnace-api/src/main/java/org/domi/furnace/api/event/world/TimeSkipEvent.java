// 하루 시각이 건너뛰기 직전에 불린다(Paper TimeSkipEvent). 취소하면 시각이 바뀌지 않는다(밤 건너뛰기는 깨우기도 하지 않는다).
// skipAmount 를 바꾸면 그만큼만 건너뛴다. 원인: /time(COMMAND), 플러그인 API(CUSTOM), 충분히 잠(NIGHT_SKIP, 낮밤 순환이 켜졌을 때만).
package org.domi.furnace.api.event.world;

import org.domi.furnace.api.event.Cancellable;

public final class TimeSkipEvent extends WorldEvent implements Cancellable {
    public enum Reason { COMMAND, CUSTOM, NIGHT_SKIP }

    private final Reason reason;
    private long skipAmount;
    private boolean cancelled;

    public TimeSkipEvent(String world, Reason reason, long skipAmount) {
        super(world);
        this.reason = reason;
        this.skipAmount = skipAmount;
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public Reason reason() { return reason; }

    /** 건너뛸 틱 수(음수도 된다). */
    public long skipAmount() { return skipAmount; }

    public void setSkipAmount(long skipAmount) { this.skipAmount = skipAmount; }
}
