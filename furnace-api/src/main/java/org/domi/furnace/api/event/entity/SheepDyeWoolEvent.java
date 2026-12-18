// 플레이어가 염료로 양털 색을 바꾸기 직전(양이 살아 있고 깎이지 않았고 색이 다를 때) 양의 소유 스레드에서 불린다.
// 취소하면 양도 염료도 그대로고, color 를 바꾸면 바뀐 색으로 물든다(염료 하나는 그대로 줄어든다). color 는 양털 색 번호(0 흰색 … 15 검정).
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class SheepDyeWoolEvent extends EntityEvent implements Cancellable {

    private final Player player;
    private int color;
    private boolean cancelled;

    public SheepDyeWoolEvent(Entity sheep, Player player, int color) {
        super(sheep);
        this.player = player;
        this.color = color;
    }

    /** 염색하는 플레이어. */
    public Player player() { return player; }

    public int color() { return color; }

    public void setColor(int color) { this.color = color; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
