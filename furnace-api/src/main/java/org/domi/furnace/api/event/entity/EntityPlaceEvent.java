// 플레이어가 아이템으로 개체(갑옷 거치대·보트·광산 수레·엔드 수정)를 놓기 직전에 불린다. 취소하면 놓이지 않고 아이템도 그대로다. entity() 가 놓일 개체다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class EntityPlaceEvent extends EntityEvent implements Cancellable {

    private final Player player;

    public EntityPlaceEvent(Entity entity, Player player) {
        super(entity);
        this.player = player;
    }

    public Player player() { return player; }

    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
