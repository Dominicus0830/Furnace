// 거북이 알을 낳기 직전(Paper TurtleLayEggEvent) 그 거북의 region 스레드에서 불린다. 알 개수는 거북 난수로 이미 정해져 있고(1~4), 취소하면 알을 놓지 않는다(알 품기는 끝난다).
// eggCount 를 1 미만으로 두면 취소로 취급하고, 4 를 넘으면 4 로 줄인다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.Location;

public final class TurtleLayEggEvent extends EntityEvent implements Cancellable {

    private final Location location;
    private int eggCount;
    private boolean cancelled;

    public TurtleLayEggEvent(Entity turtle, Location location, int eggCount) {
        super(turtle);
        this.location = location;
        this.eggCount = eggCount;
    }

    /** 알이 놓일 블록 위치. */
    public Location location() { return location; }

    public int eggCount() { return eggCount; }

    public void eggCount(int eggCount) {
        if (eggCount < 1) { cancelled = true; return; }
        this.eggCount = Math.min(eggCount, 4);
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
