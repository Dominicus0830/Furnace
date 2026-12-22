// 플레이어 통계 다리(2026-12-05). 호환 계층의 Bukkit OfflinePlayer get/set/increment/decrementStatistic 이 서버 통계(world/stats/<uuid>.json)를
// 읽고 쓰는 길이다. 불안정한 내부 다리다(호환 계층 전용).
package org.domi.furnace.api.internal;

import java.util.UUID;

/**
 * 통계 이름은 서버 안쪽 이름이다: 사용자 통계 {@code minecraft:jump}, 종류가 있는 통계 {@code minecraft:mined:minecraft:stone}.
 * 접속한 플레이어는 지금 통계, 아니면 저장 파일을 읽고 쓴다(Paper CraftOfflinePlayer 처럼 쓰면 바로 저장).
 */
public interface StatsInternals {

    /** 그 통계가 있는가(종류의 레지스트리에 값이 있는가). */
    boolean valid(String stat);

    /** 통계 값(없으면 0). */
    int get(UUID player, String stat);

    /**
     * 통계 값을 정한다(바닐라 ServerStatsCounter.setValue — 사건 없음, 다음 통계 패킷에 실린다). 접속한 플레이어면 그 통계 기준 점수도 모든 점수판에서
     * 같은 값으로(Paper CraftStatistic.setStatistic 의 forAllObjectives). 모르는 통계는 무시.
     */
    void set(UUID player, String stat, int value);

    /** 통계 값만 정한다(NMS {@code ServerStatsCounter#setValue}): {@link #set} 과 같지만 점수판 목표는 건드리지 않는다. */
    default void setValue(UUID player, String stat, int value) { set(player, stat, value); }

    /** 그 플레이어의 모든 통계(값이 있는 것만, 서버 안쪽 이름 → 값). 호환 계층 NMS StatsCounter.stats 보기가 읽는다. */
    java.util.Map<String, Integer> all(UUID player);

    /** 클라이언트에 아직 안 보낸(바뀐) 통계 이름. 접속하지 않은 플레이어는 늘 빈 목록. */
    java.util.List<String> dirty(UUID player);

    /** 그 통계를 바뀐 것으로 표시한다(바닐라 {@code dirty.add}). 접속하지 않은 플레이어는 무시. */
    void markDirty(UUID player, String stat);

    /** 바뀐 표시를 모두 지운다(바닐라 {@code dirty.clear}). 접속하지 않은 플레이어는 무시. */
    void clearDirty(UUID player);

    /** 그 플레이어의 통계 파일(world/stats/&lt;uuid&gt;.json). 저장 폴더가 없는 서버(시험)는 null. */
    java.nio.file.Path file(UUID player);
}
