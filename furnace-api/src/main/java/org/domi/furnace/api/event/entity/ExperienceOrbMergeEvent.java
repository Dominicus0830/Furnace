// 가까운 경험치 구슬 둘이 하나로 합쳐지기 직전에 구슬의 region 스레드에서 불린다(Paper ExperienceOrbMergeEvent). entity() 가 남는 구슬이다. 취소하면 합치지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class ExperienceOrbMergeEvent extends EntityEvent implements Cancellable {

    private final Entity source;
    private boolean cancelled;

    public ExperienceOrbMergeEvent(Entity entity, Entity source) {
        super(entity);
        this.source = source;
    }

    /** 합쳐져 없어질 구슬. */
    public Entity source() { return source; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
