// 월드 경계 보간이 끝난 틱에, 정적 크기로 바뀌기 직전 불린다(Paper WorldBorderBoundsChangeFinishEvent). 취소할 수 없다.
package org.domi.furnace.api.event.world;

public final class WorldBorderBoundsChangeFinishEvent extends WorldEvent {

    private final double oldSize, newSize, duration;

    public WorldBorderBoundsChangeFinishEvent(String world, double oldSize, double newSize, double duration) {
        super(world);
        this.oldSize = oldSize;
        this.newSize = newSize;
        this.duration = duration;
    }

    public double oldSize() { return oldSize; }

    public double newSize() { return newSize; }

    /** 보간 시간(ms). */
    public double duration() { return duration; }
}
