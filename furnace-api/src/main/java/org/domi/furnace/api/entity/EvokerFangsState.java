// 소환사 송곳니(Paper EvokerFangs)의 지금 상태 손잡이: 준비 틱·소유자. 같은 소유 스레드 규칙을 따른다.
package org.domi.furnace.api.entity;

import java.util.UUID;

public interface EvokerFangsState extends EntityState {

    /** 솟기까지 남은 준비 틱(바닐라 warmupDelayTicks). */
    int attackDelay();

    void setAttackDelay(int ticks);

    /** 소유자(소환사) UUID. 사라졌거나 없으면 null. */
    UUID ownerUuid();

    /** 소유자를 바꾼다(null 이면 없앤다). 살아 있는 생물이 아니면 무시한다(바닐라 setOwner 는 LivingEntity 만 받는다). */
    void setOwnerUuid(UUID owner);
}
