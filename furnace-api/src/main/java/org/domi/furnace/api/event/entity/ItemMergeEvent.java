// 바닥 아이템 둘이 합쳐지기 직전에 합치는 쪽(target)의 region 스레드에서 불린다(Paper ItemMergeEvent).
// entity() 는 합쳐져 없어질 쪽, target() 은 개수가 늘어나는 쪽이다. 취소하면 합치지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class ItemMergeEvent extends EntityEvent implements Cancellable {

    private final Entity target;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public ItemMergeEvent(Entity item, Entity target) {
        super(item);
        this.target = target;
    }

    public Entity target() { return target; }
}
