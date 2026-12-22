// 틱 구역 하나({@link TickZones}). 아무 스레드에서 읽고 바꾼다. 바꾼 값은 그 구역을 가진 region 의 다음 틱부터 걸린다.
package org.domi.furnace.api.world;

import org.domi.furnace.api.plugin.FurnacePlugin;

public interface TickZone {

    /** {@link #randomTickSpeed()} 가 이 값이면 게임 규칙 randomTickSpeed 를 따른다. */
    int FOLLOW_GAME_RULE = -1;

    /** {@link #entityActivationRange()} 가 이 값이면 서버 설정(entity-activation-range)을 따른다. */
    int FOLLOW_CONFIG = -1;

    FurnacePlugin owner();

    /** 차원 키(minecraft:overworld). */
    String world();

    int minChunkX();

    int minChunkZ();

    int maxChunkX();

    int maxChunkZ();

    /** 그 청크가 이 구역 안인가(양 끝 포함). */
    default boolean contains(int chunkX, int chunkZ) {
        return chunkX >= minChunkX() && chunkX <= maxChunkX() && chunkZ >= minChunkZ() && chunkZ <= maxChunkZ();
    }

    /** 얼렸는가. */
    boolean frozen();

    /** 얼리거나 푼다. 지운 구역이면 IllegalStateException. */
    void setFrozen(boolean frozen);

    /** 이 구역의 무작위 틱 속도, 게임 규칙을 따르면 {@link #FOLLOW_GAME_RULE}. */
    int randomTickSpeed();

    /**
     * 무작위 틱 속도를 정한다(0..{@link TickZones#MAX_RANDOM_TICK_SPEED}), {@link #FOLLOW_GAME_RULE} 이면 게임 규칙으로 되돌린다.
     * 범위 밖은 IllegalArgumentException, 지운 구역이면 IllegalStateException.
     */
    void setRandomTickSpeed(int speed);

    /**
     * 얼린 구역을 ticks 틱만 진행시키고 다시 얼린다(/tick step 의 구역판). 구역을 가진 region 마다 그 region 의 틱으로 센다. 진행 중에 다시 부르면
     * 새 값으로 바뀐다. 얼리지 않은 구역이면 아무것도 안 하고 false, ticks 가 1 보다 작으면 IllegalArgumentException, 지운 구역이면
     * IllegalStateException. /tick freeze 로 월드 전체가 멈춘 동안에는 세지 않는다.
     */
    boolean step(int ticks);

    /** {@link #step} 을 그만두고 곧바로 다시 얼린다. */
    void stopStepping();

    /** 이 구역 안 엔티티의 활성 범위(블록), 서버 설정을 따르면 {@link #FOLLOW_CONFIG}. */
    int entityActivationRange();

    /**
     * 이 구역 안 엔티티의 활성 범위(Spigot·Paper entity-activation-range)를 종류별 설정 대신 이 값으로: 플레이어가 이 거리 안에 있어야 제 틱을 돈다.
     * 0 이면 거리와 상관없이 늘 돈다, {@link #FOLLOW_CONFIG} 면 설정으로. 서버의 활성 범위 기능이 꺼져 있으면 모든 엔티티가 늘 돌아 뜻이 없다.
     * 시뮬레이션 거리를 넘지 못한다. 범위 밖 값은 IllegalArgumentException, 지운 구역이면 IllegalStateException.
     */
    void setEntityActivationRange(int blocks);

    /** 지워졌는가(remove·주인 꺼짐·월드 내림). */
    boolean removed();

    /** 지운다. 이미 지웠으면 아무것도 안 한다. */
    void remove();
}
