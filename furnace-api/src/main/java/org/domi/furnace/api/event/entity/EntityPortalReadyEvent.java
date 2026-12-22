// 엔티티(플레이어 포함)가 지옥문에서 기다릴 만큼 기다려 넘어갈 준비가 된 순간 엔티티의 region 스레드에서 불린다(Paper EntityPortalReadyEvent).
// 갈 월드를 바꿀 수 있다. 취소하면 차원문 대기를 처음부터 다시 한다. 이어서 PlayerPortalEvent·EntityPortalEvent 가 불린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityPortalReadyEvent extends EntityEvent implements Cancellable {

    private String targetWorld;
    private boolean cancelled;

    public EntityPortalReadyEvent(Entity entity, String targetWorld) {
        super(entity);
        this.targetWorld = targetWorld;
    }

    /** 갈 월드 이름. 갈 월드가 없으면(네더를 껐다) null. */
    public String targetWorld() { return targetWorld; }

    /** 갈 월드를 바꾼다. null 이면 넘어가지 않는다. */
    public void targetWorld(String world) { this.targetWorld = world; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
