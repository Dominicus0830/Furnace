package org.bukkit.entity;

import org.bukkit.attribute.Attribute;
import org.jetbrains.annotations.Nullable;

/**
 * Paper 1.21.1 Damageable. 체력 메서드는 Paper 처럼 여기 선언한다 — {@code ((Damageable) e).getHealth()} 로 컴파일한 플러그인이
 * Damageable 에서 메서드를 찾는다.
 */
public interface Damageable extends Entity {

    /** generic 피해. */
    void damage(double amount);



    /** 원인 엔티티가 사람이면 player_attack, 생물이면 mob_attack, 그 밖은 generic 피해. */
    void damage(double amount, Entity source);





    double getHealth();

    void setHealth(double health);

    double getAbsorptionAmount();

    /** 0 이상 유한해야 한다. 최대 흡수(generic.max_absorption)를 넘으면 잘린다. */
    void setAbsorptionAmount(double amount);

    double getMaxHealth();

    /** generic.max_health 기본값을 바꾸고, 체력이 그보다 크면 깎는다. */
    void setMaxHealth(double health);

    /** generic.max_health 기본값을 속성 기본값(20)으로. */
    void resetMaxHealth();
}
