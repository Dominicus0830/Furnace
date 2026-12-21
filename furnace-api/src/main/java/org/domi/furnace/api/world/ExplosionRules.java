// 폭발 하나의 규칙 덮어쓰기(바닐라 ExplosionDamageCalculator). 덮어쓰지 않은 메서드는 바닐라 기본값 그대로다.
package org.domi.furnace.api.world;

import org.domi.furnace.api.entity.Entity;

/**
 * 모든 메서드는 폭발이 도는 region 스레드에서 불린다(엔티티를 바로 읽어도 된다). 규칙을 넘기면 원인 엔티티 기준 저항(위더 해골 등)
 * 대신 바닐라 기본 계산기를 바탕으로 한다.
 */
public interface ExplosionRules {

    /** 그 칸의 폭발 저항. {@code vanilla} 는 블록·유체 저항 중 큰 값(공기면 NaN = 광선이 줄지 않음). NaN 을 돌려주면 줄지 않는다. */
    default float blockResistance(BlockPos pos, float vanilla) { return vanilla; }

    /** 광선 힘 {@code power} 가 남은 그 칸이 터지는가(바닐라는 늘 참). 거짓이면 그 칸은 남고 드롭도 없다. */
    default boolean blockExplodes(BlockPos pos, float power) { return true; }

    /** 그 엔티티(플레이어 포함)가 피해·밀림을 받는가. */
    default boolean affectsEntity(Entity target) { return true; }

    /** 밀림 배수(바닐라 1). */
    default float knockbackMultiplier(Entity target) { return 1.0F; }

    /** 피해량. {@code vanilla} 는 바닐라 계산 값. */
    default float damage(Entity target, float vanilla) { return vanilla; }
}
