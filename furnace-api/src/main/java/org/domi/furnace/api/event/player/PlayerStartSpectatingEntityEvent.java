// 관전자가 시점을 다른 엔티티로 옮기기 직전(관전 대상 클릭·/spectate·플러그인)에 그 플레이어의 region 스레드에서 불린다. 취소하면 시점이 그대로다.
// 지금 시점이 자기 자신일 때 current 는 그 플레이어 자신이다(Paper 와 같다).
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerStartSpectatingEntityEvent extends PlayerEvent implements Cancellable {

    private final Entity current;
    private final Entity target;
    private boolean cancelled;

    public PlayerStartSpectatingEntityEvent(Player player, Entity current, Entity target) {
        super(player);
        this.current = current;
        this.target = target;
    }

    /** 지금 시점의 엔티티(자기 시점이면 플레이어 자신). */
    public Entity current() { return current; }

    /** 새로 보게 될 엔티티. */
    public Entity target() { return target; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
