// 플레이어가 원인인 피해(근접·쏜 화살·켠 TNT 등)가 엔티티에 들어가기 직전에, 맞은 엔티티를 가진 region 스레드에서 불린다
// (Paper PlayerAttackEntityCooldownResetEvent, LivingEntity.actuallyHurt). 취소하면 그 플레이어의 공격 쿨다운이 초기화되지 않는다.
// 구독자가 없으면 객체를 만들지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerAttackEntityCooldownResetEvent extends PlayerEvent implements Cancellable {

    private final Entity attackedEntity;
    private final float cooledAttackStrength;
    private boolean cancelled;

    public PlayerAttackEntityCooldownResetEvent(Player player, Entity attackedEntity, float cooledAttackStrength) {
        super(player);
        this.attackedEntity = attackedEntity;
        this.cooledAttackStrength = cooledAttackStrength;
    }

    /** 피해를 받는 엔티티. */
    public Entity attackedEntity() { return attackedEntity; }

    /** 초기화 직전 공격 힘(getAttackStrengthScale(0), 0~1). */
    public float cooledAttackStrength() { return cooledAttackStrength; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
