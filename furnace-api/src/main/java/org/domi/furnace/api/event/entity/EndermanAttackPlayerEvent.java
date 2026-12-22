// 엔더맨이 자기를 쳐다본 플레이어를 공격할지 정할 때마다 엔더맨의 region 스레드에서 불린다(Paper EndermanAttackPlayerEvent).
// 쳐다보지 않았거나 조각된 호박을 썼으면 처음부터 취소된 채로 불린다. 취소를 풀면 쳐다본 것으로, 취소하면 쳐다보지 않은 것으로 본다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class EndermanAttackPlayerEvent extends EntityEvent implements Cancellable {

    private final Player player;
    private boolean cancelled;

    public EndermanAttackPlayerEvent(Entity entity, Player player) {
        super(entity);
        this.player = player;
    }

    /** 쳐다본 플레이어. */
    public Player player() { return player; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
