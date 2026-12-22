// ElderGuardianAppearanceEvent — 엘더 가디언이 플레이어 화면에 유령처럼 나타나기 직전. 취소하면 화면에 나타나지 않는다(채굴 피로는 그대로 걸린다). 엘더 가디언의 region 스레드에서 불린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class ElderGuardianAppearanceEvent extends EntityEvent implements Cancellable {

    private final Player affectedPlayer;
    private boolean cancelled;

    public ElderGuardianAppearanceEvent(Entity entity, Player affectedPlayer) {
        super(entity);
        this.affectedPlayer = affectedPlayer;
    }

    /** 화면에 볼 플레이어. */
    public Player affectedPlayer() { return affectedPlayer; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
