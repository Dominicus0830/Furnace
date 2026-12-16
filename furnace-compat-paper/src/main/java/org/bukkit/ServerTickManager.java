package org.bukkit;

import org.bukkit.entity.Entity;

/**
 * 서버 틱 속도·정지·sprint 제어(Paper API). /tick 명령과 같은 상태를 바꾼다.
 * Furnace 는 region 마다 따로 틱하므로 속도·정지는 모든 region 에 함께 걸린다.
 */
public interface ServerTickManager {

    /** 서버 틱이 정상으로(정지 아니거나 정지 중 한 걸음이 남아) 도는가. */
    boolean isRunningNormally();

    /** 정지 중 한 걸음씩 진행하고 있는가. */
    boolean isStepping();

    /** sprint 중인가. */
    boolean isSprinting();

    /** 정지 중인가. */
    boolean isFrozen();

    /** 정지/해제. */
    void setFrozen(boolean frozen);

    /** 목표 틱 속도. */
    float getTickRate();

    /** 목표 틱 속도(1 이상). */
    void setTickRate(float tick);

    /** ticks 만큼 sprint 를 요청한다. 이미 sprint 중이었으면 true. */
    boolean requestGameToSprint(int ticks);

    /** sprint 를 멈춘다. sprint 중이었으면 true. */
    boolean stopSprinting();

    /** 정지 중일 때 ticks 만큼 진행한다. 정지 중이 아니면 false. */
    boolean stepGameIfPaused(int ticks);

    /** 진행(step)을 멈춘다. 진행 중이었으면 true. */
    boolean stopStepping();

    /** sprint 가 남긴 틱 수. */
    int getRemainingSprintTicks();

    /** 정지 중 남은 진행 틱 수. */
    int getFrozenTicksToRun();

    /** 이 엔티티가 지금 정지돼 있는가(플레이어는 정지되지 않는다). */
    boolean isFrozen(Entity entity);
}
