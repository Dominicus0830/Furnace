// EntityPushedByAttackEvent — 화살(밀어내기)·워든의 음파·호글린·파괴수·드래곤 날개·생물이 아닌 것을 때린 플레이어가 엔티티를 밀기 직전(Paper EntityPushedByEntityAttackEvent).
// 더할 속도를 바꾸거나 취소할 수 있다. 맞은 엔티티의 region 스레드에서 불린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityPushedByAttackEvent extends EntityEvent implements Cancellable {

    private final Entity pusher;
    private final double[] knockback;
    private boolean cancelled;

    public EntityPushedByAttackEvent(Entity entity, Entity pusher, double[] knockback) {
        super(entity);
        this.pusher = pusher;
        this.knockback = knockback.clone();
    }

    /** 미는 엔티티(화살이면 화살 자신). */
    public Entity pusher() { return pusher; }

    /** 지금 속도에 더할 벡터(x, y, z, 복사본). */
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
