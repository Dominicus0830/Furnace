package org.bukkit.entity;

/**
 * Paper 1.21.1 Damageable. 체력 메서드는 Paper 처럼 여기 선언한다 — {@code ((Damageable) e).getHealth()} 로 컴파일한 플러그인이
 * Damageable 에서 메서드를 찾는다.
 */
public interface Damageable extends Entity {

    /** generic 피해. */
    void damage(double amount);

    /** 피해 출처(유형·원인 엔티티·직접 엔티티·위치)를 따로 정한 피해. */
    void damage(double amount, org.bukkit.damage.DamageSource damageSource);

    /** 원인 엔티티가 사람이면 player_attack, 생물이면 mob_attack, 그 밖은 generic 피해. */
    void damage(double amount, Entity source);

    /** 까닭 CUSTOM 으로 회복한다. */
    default void heal(double amount) { heal(amount, org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason.CUSTOM); }

    /** 살아 있으면 EntityRegainHealthEvent 를 내고, 취소 아니면 그만큼 회복한다(최대 체력으로 자름). */
    void heal(double amount, org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason reason);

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
