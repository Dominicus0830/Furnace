// 물이나 용암에 든 슬라임이 헤엄치기로 정하는 순간 슬라임의 region 스레드에서 불린다(Paper SlimeSwimEvent). 취소하면 이번에는 떠오르지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class SlimeSwimEvent extends EntityEvent implements Cancellable {

    private boolean cancelled;

    public SlimeSwimEvent(Entity entity) {
        super(entity);
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
