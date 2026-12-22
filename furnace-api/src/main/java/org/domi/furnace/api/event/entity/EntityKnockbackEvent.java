// 생물(플레이어 포함)이 밀리기 직전에 그 생물의 region 스레드에서 불린다(Paper CraftEventFactory.callEntityKnockbackEvent).
// 원인: DAMAGE(때린 엔티티가 없는 피해), ENTITY_ATTACK, SWEEP_ATTACK(휩쓸기), SHIELD_BLOCK(막은 쪽이 밀림), EXPLOSION, UNKNOWN(플러그인이 knockback 을 부름).
// 화살의 밀어내기나 워든의 음파처럼 그냥 미는 것은 EntityPushedByAttackEvent 다.
// knockback() 은 지금 속도에 더할 벡터다. 바꾸면 그 벡터가 더해지고(폭발이면 맞은 플레이어 목록·폭발 패킷의 밀림도 그 값), 취소하면 밀리지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.LivingEntity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityKnockbackEvent extends EntityEvent implements Cancellable {

    /** Paper EntityKnockbackEvent.Cause 와 같은 이름. */
    public enum Cause { DAMAGE, ENTITY_ATTACK, EXPLOSION, SHIELD_BLOCK, SWEEP_ATTACK, PUSH, UNKNOWN }

    private final Entity attacker;
    private final Entity damager;
    private final Cause cause;
    private final double force;
    private final double[] velocity;
    private final double[] knockback;
    private boolean cancelled;

    /**
     * @param attacker Bukkit 쪽 원인(EntityKnockbackByEntityEvent#getSourceEntity — 폭발이면 폭발한 엔티티), 없으면 null
     * @param damager  Paper 쪽 원인(EntityKnockbackByEntityEvent#getHitBy — 폭발이면 피해 원인, 없으면 폭발한 엔티티), 없으면 null
     * @param force    밀림 세기(Bukkit getForce)
     * @param velocity 지금 속도(x, y, z) — Bukkit 최종 속도 = 지금 속도 + knockback
     * @param knockback 더할 벡터(x, y, z)
     */
    public EntityKnockbackEvent(LivingEntity entity, Entity attacker, Entity damager, Cause cause, double force, double[] velocity, double[] knockback) {
        super(entity);
        this.attacker = attacker;
        this.damager = damager;
        this.cause = cause;
        this.force = force;
        this.velocity = velocity.clone();
        this.knockback = knockback.clone();
    }

    @Override
    public LivingEntity entity() { return (LivingEntity) super.entity(); }

    public Entity attacker() { return attacker; }

    public Entity damager() { return damager; }

    public Cause cause() { return cause; }

    public double force() { return force; }

    /** 이벤트를 만들 때의 속도(복사본). */
    public double[] velocity() { return velocity.clone(); }

    /** 더할 벡터(복사본). */
    public double[] knockback() { return knockback.clone(); }

    public void setKnockback(double x, double y, double z) {
        knockback[0] = x;
        knockback[1] = y;
        knockback[2] = z;
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
