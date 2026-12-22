// ShulkerDuplicateEvent — 셜커가 셜커 탄환에 맞아 둘로 늘기 직전. entity() 는 아직 월드에 없는 새 셜커다. 원래 셜커의 region 스레드에서 불린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class ShulkerDuplicateEvent extends EntityEvent implements Cancellable {

    private final Entity parent;
    private boolean cancelled;

    public ShulkerDuplicateEvent(Entity entity, Entity parent) {
        super(entity);
        this.parent = parent;
    }

    /** 원래 셜커. */
    public Entity parent() { return parent; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
