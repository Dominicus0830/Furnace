// 관전자가 엔티티 시점에서 자기 시점으로 돌아오기 직전(웅크리기·대상이 사라짐·/spectate·플러그인)에 그 플레이어의 region 스레드에서 불린다. 취소하면 시점이 그대로다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerStopSpectatingEntityEvent extends PlayerEvent implements Cancellable {

    private final Entity target;
    private boolean cancelled;

    public PlayerStopSpectatingEntityEvent(Player player, Entity target) {
        super(player);
        this.target = target;
    }

    /** 지금까지 보던 엔티티. */
    public Entity target() { return target; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
