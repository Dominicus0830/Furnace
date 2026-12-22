// 플레이어가 엔티티를 때리는 처리를 시작하기 직전에 플레이어의 region 스레드에서 불린다(Paper PrePlayerAttackEntityEvent). 피해를 계산하기 전이라 취소하면 피해, 밀려남, 소리가 모두 없다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PrePlayerAttackEntityEvent extends PlayerEvent implements Cancellable {

    private final Entity attacked;
    private final boolean willAttack;
    private boolean cancelled;

    public PrePlayerAttackEntityEvent(Player player, Entity attacked, boolean willAttack) {
        super(player);
        this.attacked = attacked;
        this.willAttack = willAttack;
    }

    /** 맞는 엔티티. */
    public Entity attacked() { return attacked; }

    /** 때릴 수 있는 엔티티면 참. 거짓이면 취소하지 않아도 피해가 없다. */
    public boolean willAttack() { return willAttack; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
