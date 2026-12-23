// 박쥐가 매달려 자거나 깨어나기 직전에 박쥐를 가진 region 스레드에서 불린다. 취소하면 지금 상태로 남는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class BatToggleSleepEvent extends EntityEvent implements Cancellable {

    private final boolean awake;
    private boolean cancelled;

    public BatToggleSleepEvent(Entity entity, boolean awake) {
        super(entity);
        this.awake = awake;
    }

    /** 깨어나는 것이면 참, 매달리는 것이면 거짓. */
    public boolean awake() { return awake; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
