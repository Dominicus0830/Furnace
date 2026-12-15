// 효과 구름(Paper AreaEffectCloud)의 지금 상태 손잡이: 반경·지속·대기·재적용 간격. 같은 소유 스레드 규칙을 따른다.
package org.domi.furnace.api.entity;

public interface AreaEffectCloudState extends EntityState {

    /** 반경(칸). 바닐라처럼 쓸 때 0~32 로 자른다. */
    float radius();

    void setRadius(float radius);

    /** 효과를 한 번 줄 때마다 더해지는 반경(보통 음수). */
    float radiusOnUse();

    void setRadiusOnUse(float radius);

    /** 틱마다 더해지는 반경. */
    float radiusPerTick();

    void setRadiusPerTick(float radius);

    /** 남은 지속 시간(틱). */
    int duration();

    void setDuration(int ticks);

    /** 효과를 한 번 줄 때마다 더해지는 지속 시간. */
    int durationOnUse();

    void setDurationOnUse(int ticks);

    /** 효과가 시작되기 전 대기(틱). */
    int waitTime();

    void setWaitTime(int ticks);

    /** 같은 생물에게 효과를 다시 주기까지의 간격(틱). */
    int reapplicationDelay();

    void setReapplicationDelay(int ticks);
}
