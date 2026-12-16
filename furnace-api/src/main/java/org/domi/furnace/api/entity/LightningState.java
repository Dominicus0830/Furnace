// 번개(Paper LightningStrike)의 지금 상태 손잡이: 남은 생명 틱·번쩍임 횟수·효과 전용 여부·원인 플레이어. 같은 소유 스레드 규칙을 따른다.
package org.domi.furnace.api.entity;

import java.util.UUID;

public interface LightningState extends EntityState {

    /** 바닐라 life(처음 2). */
    int life();

    void setLife(int ticks);

    /** 남은 번쩍임 횟수(바닐라 flashes). */
    int flashes();

    void setFlashes(int flashes);

    /** 피해·불 없이 보이기만 하는 번개인가(Paper isEffect = visualOnly). */
    boolean effect();

    /** 번개를 부른 플레이어 UUID. 없으면 null. */
    UUID causingPlayer();

    /** 원인 플레이어를 바꾼다(null 이면 없앤다). 이 서버에서 못 찾는 플레이어면 없앤다. */
    void setCausingPlayer(UUID player);
}
