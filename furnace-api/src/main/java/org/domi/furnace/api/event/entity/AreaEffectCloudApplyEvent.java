// 효과 구름이 안에 든 생물들에게 효과를 걸기 직전에 구름을 가진 region 스레드에서 불린다. 목록에서 빼면 그 생물에게는 걸지 않는다. 취소하면 아무에게도 걸지 않는다.
package org.domi.furnace.api.event.entity;

import java.util.List;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class AreaEffectCloudApplyEvent extends EntityEvent implements Cancellable {

    private final List<Entity> affectedEntities;
    private boolean cancelled;

    public AreaEffectCloudApplyEvent(Entity entity, List<Entity> affectedEntities) {
        super(entity);
        this.affectedEntities = affectedEntities;
    }

    /** 효과를 받을 생물들. 바꿀 수 있는 목록이다. */
    public List<Entity> affectedEntities() { return affectedEntities; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
