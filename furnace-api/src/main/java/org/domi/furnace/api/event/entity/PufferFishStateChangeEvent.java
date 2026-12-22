// PufferFishStateChangeEvent — 복어가 부풀거나 가라앉아 모양이 한 단계 바뀌기 직전. 취소하면 그 틱에는 바뀌지 않고 다음 틱에 다시 묻는다. 복어의 region 스레드에서 불린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class PufferFishStateChangeEvent extends EntityEvent implements Cancellable {

    private final int newPuffState;
    private boolean cancelled;

    public PufferFishStateChangeEvent(Entity entity, int newPuffState) {
        super(entity);
        this.newPuffState = newPuffState;
    }

    /** 바뀔 단계(0 보통, 1 반쯤, 2 다 부풂). */
    public int newPuffState() { return newPuffState; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
