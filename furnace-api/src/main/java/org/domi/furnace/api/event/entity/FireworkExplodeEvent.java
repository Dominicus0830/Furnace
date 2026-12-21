// 불꽃 로켓이 터지기 직전(수명이 다했거나 맞았을 때)에 그 개체의 region 스레드에서 불린다(Bukkit FireworkExplodeEvent). 취소하면 터지지 않고 계속 날아간다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class FireworkExplodeEvent extends EntityEvent implements Cancellable {

    private boolean cancelled;

    public FireworkExplodeEvent(Entity firework) { super(firework); }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
