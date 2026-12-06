// 엔티티가 터지기 직전(Paper ExplosionPrimeEvent)에 그 엔티티의 region 스레드에서 불린다. 크리퍼·점화된 TNT·TNT 수레·큰 불덩이·
// 위더 해골·위더 탄생·엔드 수정이 낸다. 취소하면 터지지 않고(크리퍼는 도화선이 꺼지고, TNT 수레는 불이 꺼진다), 세기·불을 바꾸면 그대로 터진다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class ExplosionPrimeEvent extends EntityEvent implements Cancellable {

    private float radius;
    private boolean fire;
    private boolean cancelled;

    public ExplosionPrimeEvent(Entity entity, float radius, boolean fire) {
        super(entity);
        this.radius = radius;
        this.fire = fire;
    }

    /** 폭발 세기(바닐라 radius). */
    public float radius() { return radius; }

    public void radius(float radius) { this.radius = radius; }

    /** 폭발이 불을 내는가. */
    public boolean fire() { return fire; }

    public void fire(boolean fire) { this.fire = fire; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
