// 틱 구역 API — Furnace.server().tickZones() (Furnace 전용, Paper·Folia 에는 없다).
// 플러그인이 월드의 청크 사각형 하나를 "틱 구역"으로 잡고, 그 안의 월드 진행을 바꾼다.
//  - 얼리기: 그 구역만 /tick freeze 와 같다. 예약 틱(블록·유체)·무작위 틱·날씨 칸 틱·자연 스폰·블록 엔티티·엔티티 틱이 멈춘다.
//    플레이어와 플레이어가 탄 엔티티는 바닐라 /tick freeze 처럼 계속 돈다. 블록 이벤트(피스톤·상자 열림)·방송·빛은 돈다.
//    게임 시간은 차원 전체 값이라 멈추지 않는다. 그래서 얼린 동안 때가 지난 예약 틱은 풀릴 때 한꺼번에 돈다
//    (청크가 틱 범위를 벗어났다 돌아올 때와 같다).
//  - 진행(step): 얼린 구역을 N 틱만 돌리고 다시 얼린다.
//  - 엔티티 활성 범위: 그 구역 안의 엔티티만 설정 대신 이 거리로 판정한다(0 이면 늘 활성).
//  - 무작위 틱 속도: 그 구역 청크만 게임 규칙 randomTickSpeed 대신 이 값으로 돈다(0 이면 무작위 틱·눈·얼음 칸 없음).
// 구역이 없으면 서버는 예전 길만 돈다. 바뀐 값은 그 구역을 가진 region 의 다음 틱부터 걸린다. 아무 스레드에서 불러도 된다.
// 구역은 주인 플러그인 몫이다. 주인이 꺼지면(핫 리로드 포함) 서버가 모두 지운다. 저장되지 않는다(다시 켜면 플러그인이 다시 만든다).
// 여러 구역이 겹치면: 하나라도 얼렸으면 얼고, 무작위 틱 속도와 활성 범위는 나중에 만든 구역의 값이 이긴다.
package org.domi.furnace.api.world;

import java.util.List;
import org.domi.furnace.api.plugin.FurnacePlugin;

public interface TickZones {

    /** 무작위 틱 속도 상한(바닐라 게임 규칙은 상한이 없지만 칸 수가 그대로 틱 비용이다). */
    int MAX_RANDOM_TICK_SPEED = 4096;

    /**
     * 청크 사각형 [minChunkX..maxChunkX] × [minChunkZ..maxChunkZ](양 끝 포함)에 구역을 만든다. 처음에는 아무것도 바꾸지 않는다
     * (얼리지 않음, 무작위 틱 속도는 게임 규칙).
     *
     * @throws IllegalArgumentException min 이 max 보다 크다
     * @throws IllegalStateException 주인이 꺼졌거나 내린 월드
     */
    TickZone create(FurnacePlugin owner, World world, int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ);

    /** 그 월드의 모든 구역(만든 차례). */
    List<TickZone> zones(World world);

    /** owner 가 만든 구역(만든 차례). */
    List<TickZone> zones(FurnacePlugin owner);

    /** 그 청크를 덮는 구역(만든 차례). */
    List<TickZone> zonesAt(World world, int chunkX, int chunkZ);

    /** 그 청크가 어떤 구역 때문에 얼어 있는가(/tick freeze 는 따로 — {@link TickControl#frozen()}). */
    default boolean frozenAt(World world, int chunkX, int chunkZ) {
        for (TickZone z : zonesAt(world, chunkX, chunkZ)) if (z.frozen()) return true;
        return false;
    }

    /** owner 의 구역을 모두 지우고 지운 개수를 돌려준다. 플러그인이 꺼질 때 서버가 저절로 부른다. */
    int removeAll(FurnacePlugin owner);
}
