// 게임 이벤트(발소리·블록 열림·폭발 등 진동이 되는 일)가 퍼지기 직전(Paper GenericGameEvent) 그 이벤트가 난 칸을 가진 region 스레드에서 불린다.
// 매우 자주 불리므로 구독자가 있을 때만 만든다. 취소하면 아무 리스너(스컬크 감지기 등)도 받지 않고, radius 를 바꾸면 그 반경의 구역들만 찾아본다.
package org.domi.furnace.api.event.world;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.Location;

public final class GenericGameEvent extends WorldEvent implements Cancellable {

    private final String event;
    private final Location location;
    private final Entity entity;
    private int radius;
    private boolean cancelled;

    public GenericGameEvent(String world, String event, Location location, Entity entity, int radius) {
        super(world);
        this.event = event;
        this.location = location;
        this.entity = entity;
        this.radius = radius;
    }

    /** 게임 이벤트 키(minecraft:step, minecraft:block_place …). */
    public String event() { return event; }

    /** 난 칸(블록 좌표, Paper 처럼 칸 모서리). */
    public Location location() { return location; }

    /** 일으킨 엔티티, 없으면 null. */
    public Entity entity() { return entity; }

    /** 퍼질 블록 반경(처음엔 이벤트 종류의 알림 반경). */
    public int radius() { return radius; }

    public void radius(int radius) {
        if (radius < 0) throw new IllegalArgumentException("radius must be >= 0");
        this.radius = radius;
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
