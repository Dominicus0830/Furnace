// 플레이어가 엔티티(다른 플레이어 포함)를 보기 시작하는 순간(스폰 묶음 add_entity, 메타데이터, 속성 등을 그 플레이어에게 보내기 바로 전)에 region 스레드에서 불린다.
// Paper PlayerTrackEntityEvent 와 같은 자리다. 취소하면 스폰 묶음을 보내지 않아 그 플레이어에게 보이지 않는다(추적은 이어지므로 시야를 벗어났다 돌아오면 다시 불린다).
// 구독자가 없으면 서버는 이 이벤트를 만들지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerTrackEntityEvent extends PlayerEvent implements Cancellable {

    private final Entity entity;
    private boolean cancelled;

    public PlayerTrackEntityEvent(Player player, Entity entity) {
        super(player);
        this.entity = entity;
    }

    /** 이제 보이는 엔티티(이 순간의 스냅샷). */
    public Entity entity() { return entity; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
