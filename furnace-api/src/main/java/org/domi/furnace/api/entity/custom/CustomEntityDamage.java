// 사용자 엔티티가 받는 피해 한 번(바닐라 DamageSource + 양).
package org.domi.furnace.api.entity.custom;

import org.domi.furnace.api.entity.Entity;

/** 서버가 만들어 {@link CustomEntityBehavior#hurt} 에 준다. 같은 값으로 {@link CustomEntity#hurtDefault} 를 부르면 서버가 원래 출처를 그대로 쓴다. */
public interface CustomEntityDamage {

    /** 피해 종류({@code minecraft:…}). */
    String type();

    /** 양. */
    float amount();

    /** 원인 엔티티(화살이면 쏜 쪽), 없으면 null. */
    Entity causing();

    /** 직접 엔티티(화살 자체), 없으면 null. */
    Entity direct();

    /** 명시 위치(x y z 복사본), 없으면 null. */
    double[] position();
}
