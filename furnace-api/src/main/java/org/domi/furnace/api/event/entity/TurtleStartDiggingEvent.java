// 거북이 알을 낳으려 땅을 파기 시작할 때(Paper TurtleStartDiggingEvent) 그 거북의 region 스레드에서 불린다.
// 취소하면 파기 상태가 켜지지 않고(카운터가 0 에 머물러), 도착해 있는 동안 매 틱 다시 불린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.Location;

public final class TurtleStartDiggingEvent extends EntityEvent implements Cancellable {

    private final Location location;
    private boolean cancelled;

    public TurtleStartDiggingEvent(Entity turtle, Location location) {
        super(turtle);
        this.location = location;
    }

    /** 파던 모래 블록(이동 목표) 위치. */
    public Location location() { return location; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
