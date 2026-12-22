// 떠도는 슬라임이 새 방향을 고른 순간 슬라임의 region 스레드에서 불린다(Paper SlimeChangeDirectionEvent). 취소하면 이번 틱에는 방향을 바꾸지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class SlimeChangeDirectionEvent extends EntityEvent implements Cancellable {

    private float newYaw;
    private boolean cancelled;

    public SlimeChangeDirectionEvent(Entity entity, float newYaw) {
        super(entity);
        this.newYaw = newYaw;
    }

    /** 새로 볼 방향(도). */
    public float newYaw() { return newYaw; }

    public void newYaw(float newYaw) { this.newYaw = newYaw; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
