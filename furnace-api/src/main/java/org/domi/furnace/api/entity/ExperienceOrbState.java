// 경험치 구슬의 지금 상태 손잡이(Paper ExperienceOrb 의 값·개수·생성 까닭·원인 엔티티). 같은 소유 스레드 규칙을 따른다.
package org.domi.furnace.api.entity;

import java.util.UUID;

public interface ExperienceOrbState extends EntityState {

    /** 구슬 하나의 경험치 값. */
    int value();

    /** 값만 바꾼다(이미 보이는 구슬 크기는 그대로 — Paper 와 같다). */
    void setValue(int value);

    /** 합쳐진 구슬 수(주울 때마다 하나씩 준다). */
    int count();

    void setCount(int count);

    /**
     * 구슬이 생긴 까닭: PLAYER_DEATH·ENTITY_DEATH·FURNACE·BREED·VILLAGER_TRADE·FISHING·BLOCK_BREAK·CUSTOM·EXP_BOTTLE·GRINDSTONE·UNKNOWN
     * (Paper ExperienceOrb.SpawnReason 이름).
     */
    String spawnReason();

    /** 구슬을 낸 원인 엔티티(죽인 엔티티·거래한 플레이어 등)의 UUID, 없으면 null. */
    UUID triggerEntityId();

    /** 구슬이 나온 엔티티(죽은 몹·주민·새끼 등)의 UUID, 없으면 null. */
    UUID sourceEntityId();
}
