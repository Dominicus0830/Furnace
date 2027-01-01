// furnace.yml entity-save-limit: 한 청크에 저장하고 불러오는 엔티티 수를 종류마다 제한한다(Paper entity-per-chunk-save-limit).
// 사는 동안은 건드리지 않고 청크 파일에 쓰거나 읽을 때 넘친 것만 버린다. 태운 것은 탈것과 함께 하나로 센다.
package org.domi.furnace.server.block;

import org.domi.furnace.server.config.game.GameKeys;
import org.domi.furnace.server.config.game.GameValues;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.EntityType;

final class EntitySaveLimit {
    private final int[] left;   // 종류 번호별 남은 자리, 음수면 제한 없음

    private EntitySaveLimit(int[] limits) { left = limits.clone(); }

    /** 청크 하나의 세는 틀, 아무것도 정하지 않았으면 null. */
    static EntitySaveLimit of(GameValues game) {
        int[] limits = game.byType(GameKeys.ENTITY_SAVE_LIMIT);
        return limits == null ? null : new EntitySaveLimit(limits);
    }

    /** 이 엔티티가 들어갈 자리가 있으면 하나 쓴다. */
    boolean take(Entity e) {
        int type = EntityType.registryId(e.type().name());
        if (left[type] < 0) return true;
        if (left[type] == 0) return false;
        left[type]--;
        return true;
    }
}
