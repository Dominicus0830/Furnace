// 사용자 엔티티 하나에 붙은 동작의 손잡이 — 동작 콜백이 받는다. 그 엔티티를 가진 region 스레드에서만 쓴다.
package org.domi.furnace.api.entity.custom;

import org.domi.furnace.api.entity.Entity;

/** 동작 콜백 안이나 {@link CustomEntities#ofNow} 로 얻는다. 모든 메서드는 그 엔티티를 가진 region 스레드에서만. */
public interface CustomEntity {

    /** 종류. */
    CustomEntityType type();

    /** 엔티티 핸들(몹이면 {@link org.domi.furnace.api.entity.Mob} — {@code aiNow()} 로 목표·두뇌, 생물이면 속성). */
    Entity entity();

    /** 이 엔티티의 동작 객체({@link CustomEntityType#behavior()} 가 만든 것). */
    CustomEntityBehavior behavior();

    /** 바탕 종류의 바닐라 틱 한 번(동작의 {@code tick} 을 거치지 않는다 — 재정의 안의 {@code super.tick()}). */
    void tickDefault();

    /** 바탕 종류의 바닐라 {@code rideTick()} 한 번({@code super.rideTick()}). */
    void rideTickDefault();

    /** 바탕 종류의 바닐라 이동 한 번({@code super.move(mover, …)}). */
    void moveDefault(MoverType mover, double dx, double dy, double dz);

    /** 바탕 종류의 바닐라 포탈 처리 한 번. */
    void handlePortalDefault();

    /** 바탕 종류의 {@code isAffectedByFluids()} 값. 생물이 아니면 IllegalArgumentException. */
    boolean affectedByFluidsDefault();

    /** 바탕 종류의 {@code dismountsUnderwater()} 값. */
    boolean dismountsUnderwaterDefault();

    /** 바탕 종류의 바닐라 피해 처리를 amount 로 한 번(동작의 {@code hurt} 를 거치지 않는다). 피해를 받았으면 true. */
    boolean hurtDefault(CustomEntityDamage damage, float amount);
}
