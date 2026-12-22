// 죽은 슬라임이나 마그마 큐브가 작은 것들로 갈라지기 직전에 슬라임의 region 스레드에서 불린다(Paper SlimeSplitEvent). 취소하거나 수를 0 이하로 하면 갈라지지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class SlimeSplitEvent extends EntityEvent implements Cancellable {

    private int count;
    private boolean cancelled;

    public SlimeSplitEvent(Entity entity, int count) {
        super(entity);
        this.count = count;
    }

    /** 나올 작은 슬라임 수. */
    public int count() { return count; }

    public void count(int count) { this.count = count; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
