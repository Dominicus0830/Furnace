// 엔티티(플레이어 포함)의 남은 공기가 바뀌기 직전 엔티티의 region 스레드에서 불린다(Paper EntityAirChangeEvent). 물속에서 줄 때, 물 밖에서 찰 때, 플러그인이 바꿀 때 모두다.
// 취소하면 공기는 그대로고 클라이언트에 지금 값을 다시 보낸다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityAirChangeEvent extends EntityEvent implements Cancellable {

    private int amount;
    private boolean cancelled;

    public EntityAirChangeEvent(Entity entity, int amount) {
        super(entity);
        this.amount = amount;
    }

    /** 새 공기 틱 수. */
    public int amount() { return amount; }

    public void amount(int amount) { this.amount = amount; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
