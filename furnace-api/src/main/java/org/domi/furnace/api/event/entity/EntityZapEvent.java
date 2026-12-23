// 번개를 맞은 돼지나 주민이 다른 몹으로 바뀌기 직전에 그 region 스레드에서 불린다. 취소하면 바뀌지 않는다. 바뀐 몹은 아직 월드에 없다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityZapEvent extends EntityEvent implements Cancellable {

    private final Entity bolt;
    private final Entity replacement;
    private boolean cancelled;

    public EntityZapEvent(Entity entity, Entity bolt, Entity replacement) {
        super(entity);
        this.bolt = bolt;
        this.replacement = replacement;
    }

    /** 맞은 번개. */
    public Entity bolt() { return bolt; }

    /** 새 몹(좀비화 피글린이나 마녀). 아직 월드에 없다. */
    public Entity replacement() { return replacement; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
