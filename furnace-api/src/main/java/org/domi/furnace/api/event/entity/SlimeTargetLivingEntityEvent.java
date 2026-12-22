// 슬라임이 표적을 향해 가기로 정할 때와 계속 쫓을지 정할 때 슬라임의 region 스레드에서 불린다(Paper SlimeTargetLivingEntityEvent). 취소하면 쫓지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class SlimeTargetLivingEntityEvent extends EntityEvent implements Cancellable {

    private final Entity target;
    private boolean cancelled;

    public SlimeTargetLivingEntityEvent(Entity entity, Entity target) {
        super(entity);
        this.target = target;
    }

    /** 쫓는 표적. */
    public Entity target() { return target; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
