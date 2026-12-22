// 틱 구역 하나({@link TickZones}). 아무 스레드에서 읽고 바꾼다. 바꾼 값은 그 구역을 가진 region 의 다음 틱부터 걸린다.
package org.domi.furnace.api.world;

import org.domi.furnace.api.plugin.FurnacePlugin;

public interface TickZone {

    /** {@link #randomTickSpeed()} 가 이 값이면 게임 규칙 randomTickSpeed 를 따른다. */
    int FOLLOW_GAME_RULE = -1;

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

    /** 지워졌는가(remove·주인 꺼짐·월드 내림). */
    boolean removed();

    /** 지운다. 이미 지웠으면 아무것도 안 한다. */
    void remove();
}
