// EntityDyeEvent — 플레이어가 길들인 늑대·고양이의 목줄을 염료로 물들이기 직전. 색을 바꾸거나 취소할 수 있다. 그 동물의 region 스레드에서 불린다.
// 양은 SheepDyeWoolEvent 다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class EntityDyeEvent extends EntityEvent implements Cancellable {

    private final Player player;
    private int color;
    private boolean cancelled;

    public EntityDyeEvent(Entity entity, Player player, int color) {
        super(entity);
        this.player = player;
        this.color = color;
    }

    /** 염색하는 플레이어. */
    public Player player() { return player; }

    /** 색 번호(0 하양 ~ 15 검정). */
    public int color() { return color; }

    public void color(int color) { this.color = color; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
