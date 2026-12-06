// 터지는 엔티티(점화된 TNT·불덩이·위더 해골·바람 돌격 등 가속 투사체)의 폭발 세기·불 손잡이(Paper Explosive). 같은 소유 스레드 규칙을 따른다.
package org.domi.furnace.api.entity;

public interface ExplosiveState extends EntityState {

    /** 터질 때 세기(TNT 기본 4, 불덩이 1 — 큰 불덩이는 저장된·가스트의 ExplosionPower). 큰 불덩이 말고는 실제 폭발이 이 값을 쓰지 않을 수 있다. */
    float yield();

    /** 세기를 바꾼다(큰 불덩이는 ExplosionPower 도 정수로 바꾼다 — Paper CraftLargeFireball). */
    void setYield(float yield);

    /** 터질 때 불을 내는가(TNT 기본 거짓, 불덩이 참 — 큰 불덩이는 만들 때의 mobGriefing). */
    boolean incendiary();

    void setIncendiary(boolean incendiary);
}
