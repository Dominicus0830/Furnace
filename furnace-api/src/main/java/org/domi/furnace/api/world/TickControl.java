// 서버 틱 제어(/tick 과 같은 상태): 틱 속도·정지·한 걸음씩 진행·sprint, 그리고 최근 틱 시간 표본.
// Furnace 는 region 마다 따로 틱하므로 "서버 틱"은 하나가 아니다. 속도는 모든 region 과 전역 틱에 함께 걸리고, 정지는 월드 진행만 멈춘다.
// 아무 스레드에서 불러도 된다. 바꾸면 접속자에게 틱 상태 패킷을 곧바로 보낸다. 정의는 /tick 명령(바닐라 TickCommand)과 같다.
package org.domi.furnace.api.world;

public interface TickControl {

    /** 목표 틱 속도(초당 틱, 기본 20). */
    float rate();

    /** 틱 속도를 바꾼다(1 이상). 모든 region·전역 틱에 걸린다. */
    void setRate(float rate);

    /** 정지 중인가(/tick freeze). */
    boolean frozen();

    /** 정지/해제. 어느 쪽이든 진행 중이던 step 은 멈춘다. 정지하면 진행 중이던 sprint 도 멈춘다. */
    void setFrozen(boolean frozen);

    /** 정지 중 한 걸음씩 진행하고 있는가(남은 걸음이 있다). */
    boolean stepping();

    /** sprint(기다림 없이 틱을 돈다) 중인가. */
    boolean sprinting();

    /** 정지 중 남은 진행 틱 수. */
    int remainingSteps();

    /** sprint 가 남긴 틱 수(sprint 중이 아니면 0). */
    int remainingSprintTicks();

    /** 정지 중이면 ticks 만큼 진행을 요청한다(이미 진행 중이면 덮어쓴다). 정지 중이 아니면 false. */
    boolean step(int ticks);

    /** 진행 중이던 step 을 멈춘다. 진행 중이었으면 true. */
    boolean stopStepping();

    /** 정지를 풀고 ticks 만큼 sprint 한다. 이미 sprint 중이었으면 true(앞의 sprint 는 보고 없이 버린다). */
    boolean sprint(int ticks);

    /** sprint 를 멈춘다(보고는 콘솔로). sprint 중이 아니었으면 false. */
    boolean stopSprinting();

    /** region 틱 하나가 걸린 시간의 지수 평균(나노초, 바닐라 0.8/0.2). */
    long averageTickNanos();

    /** 최근 region 틱 소요 시간 표본 사본(나노초, 길이 100, 아직 안 찬 칸은 0). */
    long[] tickTimesNanos();

    /**
     * 최근 {@code window} 틱(100·200·1200 — 5·10·60초)의 소요 시간 표본 사본(나노초, 틱 수로 칸을 고르는 고리, 안 찬 칸은 0).
     * 다른 길이는 IllegalArgumentException.
     */
    default long[] tickTimesNanos(int window) {
        if (window == 100) return tickTimesNanos();
        throw new IllegalArgumentException("tick time window must be 100, 200 or 1200: " + window);
    }
}
