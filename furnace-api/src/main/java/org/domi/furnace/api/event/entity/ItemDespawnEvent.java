// 바닥 아이템이 나이가 차서(기본 6000틱) 사라지기 직전에 그 아이템의 region 스레드에서 불린다(Paper ItemDespawnEvent).
// 취소하면 사라지지 않고 나이를 0 으로 되돌려 처음부터 다시 센다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class ItemDespawnEvent extends EntityEvent implements Cancellable {

    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public ItemDespawnEvent(Entity item) { super(item); }
}
