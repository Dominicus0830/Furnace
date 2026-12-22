// 해골 말 함정이 발동하기 직전에 말의 region 스레드에서 불린다(Paper SkeletonHorseTrapEvent). 취소하면 번개도 해골도 나오지 않고 함정으로 남는다.
package org.domi.furnace.api.event.entity;

import java.util.List;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class SkeletonHorseTrapEvent extends EntityEvent implements Cancellable {

    private final List<Player> eligiblePlayers;
    private boolean cancelled;

    public SkeletonHorseTrapEvent(Entity entity, List<Player> eligiblePlayers) {
        super(entity);
        this.eligiblePlayers = eligiblePlayers;
    }

    /** 함정을 발동시킬 수 있는 가까운 플레이어들. */
    public List<Player> eligiblePlayers() { return eligiblePlayers; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
