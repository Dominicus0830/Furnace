// Paper EntityCombustEvent·ByBlock·ByEntity 를 부르는 자리 도우미. 이벤트는 Paper 처럼 불붙이는 쪽 스레드에서 지금 부르고,
// 다른 region 의 플레이어는 결과 시간만 주인 스레드에서 붙인다(이때는 이벤트를 다시 부르지 않는다).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;

public final class Combust {

    private Combust() {}

    /** 처리기 뒤 초, 취소면 NaN. 구독자가 없으면 그대로. */
    public static float event(ChunkLevel level, Rider target, float seconds, Rider combuster, Pos block, boolean byBlock) {
        return level == null ? seconds : event(level.gameEvents(), target, seconds, combuster, block, byBlock);
    }

    public static float event(org.domi.furnace.server.plugin.GameEvents ev, Rider target, float seconds, Rider combuster, Pos block, boolean byBlock) {
        return ev.wantsCombust() ? ev.entityCombust(target, seconds, combuster, block, byBlock) : seconds;
    }

    /**
     * ByEntity 로 불붙이기(좀비 공격, 불붙은 화살·작은 불덩이 적중, 화염 마법 부여·화염 활): 취소면 붙이지 않는다.
     * target 이 엔티티도 플레이어도 아니면 아무것도 안 한다.
     */
    public static boolean byEntity(ChunkLevel level, Object target, Rider combuster, float seconds) {
        if (target instanceof Entity e) {
            float d = event(level, e, seconds, combuster, null, false);
            if (Float.isNaN(d)) return false;
            e.igniteForSeconds(d, false);
            return true;
        } else if (target instanceof Player p) {
            float d = event(level, p, seconds, combuster, null, false);
            if (Float.isNaN(d)) return false;
            p.runOnOwner(() -> p.igniteForSeconds(d, false));
            return true;
        }
        return false;
    }
}
