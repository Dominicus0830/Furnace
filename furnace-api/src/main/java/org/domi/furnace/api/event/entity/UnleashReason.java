// 끈이 풀리는 까닭(Bukkit EntityUnleashEvent.UnleashReason 과 같은 갈래).
package org.domi.furnace.api.event.entity;

public enum UnleashReason {
    /** 플레이어가 풀었다. Paper 는 묶인 쪽이 죽어 풀릴 때도 이 값을 쓴다. */
    PLAYER_UNLEASH,
    /** 붙잡은 쪽이 없어졌다. */
    HOLDER_GONE,
    /** 너무 멀어졌다. */
    DISTANCE,
    /** 그 밖(탈것에 탐, 다른 차원으로 옮김). */
    UNKNOWN
}
