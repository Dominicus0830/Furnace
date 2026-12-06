package org.bukkit.entity;

/** AI 가 있는 몹(Bukkit 계층 이름). 아직 대상 정하기만 있다 — 나머지 Paper 몹 메서드(인식·길찾기·바라보기 등)는 다음 차례. */
public interface Mob extends LivingEntity {

    /** 공격 대상을 정한다(null 이면 지운다). Paper 처럼 EntityTargetEvent 를 내지 않는다. */
    void setTarget(LivingEntity target);

    /** 지금 공격 대상(없으면 null). */
    LivingEntity getTarget();
}
