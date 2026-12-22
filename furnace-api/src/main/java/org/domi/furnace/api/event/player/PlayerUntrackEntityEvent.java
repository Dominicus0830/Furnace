// 플레이어가 엔티티(다른 플레이어 포함)를 그만 보게 되는 순간 region 스레드에서 불린다(Paper PlayerUntrackEntityEvent). 알림만이고 취소할 수 없다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;

public final class PlayerUntrackEntityEvent extends PlayerEvent {

    private final Entity entity;

    public PlayerUntrackEntityEvent(Player player, Entity entity) {
        super(player);
        this.entity = entity;
    }

    /** 이제 보이지 않는 엔티티. */
    public Entity entity() { return entity; }
}
