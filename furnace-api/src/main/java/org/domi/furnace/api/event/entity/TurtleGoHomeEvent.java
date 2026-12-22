// TurtleGoHomeEvent — 거북이 태어난 곳으로 돌아가기 시작하기 직전(알을 밴 거북에는 부르지 않는다). 거북의 region 스레드에서 불린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class TurtleGoHomeEvent extends EntityEvent implements Cancellable {

    private boolean cancelled;

    public TurtleGoHomeEvent(Entity entity) {
        super(entity);
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
