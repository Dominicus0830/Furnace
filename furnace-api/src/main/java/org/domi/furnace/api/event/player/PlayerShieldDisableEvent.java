// PlayerShieldDisableEvent — 도끼에 맞아 플레이어의 방패를 잠시 못 쓰게 되기 직전. 시간을 바꾸거나 취소할 수 있다. 플레이어의 region 스레드에서 불린다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerShieldDisableEvent extends PlayerEvent implements Cancellable {

    private final Entity damager;
    private int cooldown;
    private boolean cancelled;

    public PlayerShieldDisableEvent(Player player, Entity damager, int cooldown) {
        super(player);
        this.damager = damager;
        this.cooldown = cooldown;
    }

    /** 때린 엔티티. */
    public Entity damager() { return damager; }

    /** 못 쓰는 시간(틱). 기본 100. */
    public int cooldown() { return cooldown; }

    public void cooldown(int cooldown) { this.cooldown = cooldown; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
