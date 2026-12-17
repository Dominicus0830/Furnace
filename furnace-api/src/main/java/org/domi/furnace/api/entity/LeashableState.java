// 목줄에 맬 수 있는 엔티티(몹·보트 — 바닐라 Leashable)의 상태 손잡이 공통 부분. Paper PaperLeashable 이 쓴다.
package org.domi.furnace.api.entity;

public interface LeashableState extends EntityState {

    /** 목줄을 쥔 엔티티의 UUID(매여 있지 않으면 null). */
    default java.util.UUID leashHolder() { throw new UnsupportedOperationException("leashHolder"); }

    /** 그 엔티티에 맨다(이미 매여 있으면 먼저 푼다). 쥘 수 없는 대상이면 false. */
    default boolean leashTo(java.util.UUID holder) { throw new UnsupportedOperationException("leashTo"); }

    /** Paper PaperLeashable#unleash: 매여 있으면 끈 아이템 없이 풀고 true. */
    default boolean unleash() { throw new UnsupportedOperationException("unleash"); }
}
