// 전리품 상자 다시 채우기 설정(Paper paper-world-defaults.yml lootables.*)을 플러그인 쪽에서 읽는 값. 서버 설정 lootables.* 와 같다.
package org.domi.furnace.api.world;

/**
 * @param autoReplenish 다시 채우기 켜짐
 * @param restrictPlayerReloot 털어 간 플레이어는 다시 못 턴다
 * @param restrictPlayerRelootSeconds 그 제한이 풀리는 시간(초), -1 = 영영(Paper "disabled")
 */
public record LootableRules(boolean autoReplenish, boolean restrictPlayerReloot, long restrictPlayerRelootSeconds) {

    /** Paper 1.21.1 기본값. */
    public static final LootableRules PAPER_DEFAULT = new LootableRules(false, true, -1);

    /**
     * Paper PaperLootableInventoryData.canPlayerLoot: 제한이 꺼졌거나 턴 적이 없으면 참, 제한 시간이 없으면 거짓,
     * 아니면 그 시간이 지났는가(벽시계 밀리초).
     */
    public boolean canPlayerLoot(Long lastLooted) {
        if (!restrictPlayerReloot || lastLooted == null) return true;
        if (restrictPlayerRelootSeconds < 0) return false;
        return java.util.concurrent.TimeUnit.SECONDS.toMillis(restrictPlayerRelootSeconds) + lastLooted < System.currentTimeMillis();
    }
}
