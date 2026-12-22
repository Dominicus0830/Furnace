// 탈것에서 내리게 된 까닭. EntityDismountEvent·VehicleExitEvent 의 reason().
package org.domi.furnace.api.event.entity;

public enum DismountReason {
    /** 플레이어가 웅크려 스스로 내림. */
    SNEAK,
    /** 물속에 들어가면 태우지 않는 탈것(말·돼지 등)에서 눈이 잠김. */
    UNDERWATER,
    /** 순간이동(엔더 진주·후렴과·명령·플러그인 텔레포트). */
    TELEPORT,
    /** 차원 이동. */
    DIMENSION_CHANGE,
    /** 탈것이 사라졌거나 죽음. */
    VEHICLE_REMOVED,
    /** 타고 있던 쪽이 죽거나 사라짐. */
    REMOVED,
    /** 접속 종료. */
    DISCONNECT,
    /** 잠자리에 듦. */
    SLEEP,
    /** 다른 탈것으로 갈아탐. */
    SWITCH_VEHICLE,
    /** 탈것이 승객을 내보냄(길들지 않은 말이 떨어뜨림·벌집 등). */
    EJECT,
    /** 플러그인 호출. */
    PLUGIN,
    /** /ride 명령. */
    COMMAND,
    /** 그 밖(몹 AI·줄 묶기·변신 등). */
    OTHER
}
