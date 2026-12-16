// 천둥이 켜지거나 꺼지기 직전에 불린다(Paper ThunderChangeEvent). 값이 이미 같으면 부르지 않는다. 취소하면 값이 바뀌지 않는다.
// 자연 순환(NATURAL, 시간 상수가 0 이 될 때), /weather(COMMAND), 밤 건너뛰기(SLEEP), 플러그인 API(PLUGIN)에서 온다.
// 전역 틱에서 불리므로 region 상태를 직접 만지지 않는다.
package org.domi.furnace.api.event.world;

import org.domi.furnace.api.event.Cancellable;

public final class ThunderChangeEvent extends WorldEvent implements Cancellable {
    public enum Cause { COMMAND, NATURAL, SLEEP, PLUGIN }

    private final boolean to;
    private final Cause cause;
    private boolean cancelled;

    public ThunderChangeEvent(String world, boolean to, Cause cause) {
        super(world);
        this.to = to;
        this.cause = cause;
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    /** 바뀔 값: true 면 천둥이 시작된다. */
    public boolean to() { return to; }

    public Cause cause() { return cause; }
}
