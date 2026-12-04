// 월드 경계의 크기를 바꾸기 직전(Paper WorldBorderBoundsChangeEvent 와 같은 자리). 새 크기·시간을 고치거나 취소할 수 있다.
// started=true 는 보간(서서히) 시작, false 는 즉시 바꾸기(setSize, 또는 크기가 같은 lerp). 즉시 바꾸기의 duration 은 쓰이지 않는다.
// 보더를 바꾸는 스레드에서 불린다.
package org.domi.furnace.api.event.world;

import org.domi.furnace.api.event.Cancellable;

public final class WorldBorderBoundsChangeEvent extends WorldEvent implements Cancellable {

    private final boolean started;
    private final double oldSize;
    private double newSize;
    private long duration;
    private boolean cancelled;

    public WorldBorderBoundsChangeEvent(String world, boolean started, double oldSize, double newSize, long duration) {
        super(world);
        this.started = started;
        this.oldSize = oldSize;
        this.newSize = newSize;
        this.duration = duration;
    }

    /** 보간 시작이면 true, 즉시 바꾸기면 false. */
    public boolean started() { return started; }

    public double oldSize() { return oldSize; }

    public double newSize() { return newSize; }

    public void newSize(double size) { this.newSize = size; }

    /** 보간 시간(ms). */
    public long duration() { return duration; }

    public void duration(long ms) { this.duration = ms; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
