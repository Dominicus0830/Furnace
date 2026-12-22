// 슬라임이나 마그마 큐브가 떠돌며 뛰기로 정하는 순간 슬라임의 region 스레드에서 불린다(Paper SlimeWanderEvent). 취소하면 이번에는 뛰지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class SlimeWanderEvent extends EntityEvent implements Cancellable {

    private boolean cancelled;

    public SlimeWanderEvent(Entity entity) {
        super(entity);
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
