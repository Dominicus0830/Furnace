// 동물이 사랑 모드에 들어가기 직전에 동물을 가진 region 스레드에서 불린다. 취소하면 들어가지 않는다. 먹이는 그래도 줄어든다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class EntityEnterLoveModeEvent extends EntityEvent implements Cancellable {

    private final Player player;
    private int ticksInLove;
    private boolean cancelled;

    public EntityEnterLoveModeEvent(Entity entity, Player player, int ticksInLove) {
        super(entity);
        this.player = player;
        this.ticksInLove = ticksInLove;
    }

    /** 먹이를 준 플레이어. 없으면 null. */
    public Player player() { return player; }

    /** 사랑 모드가 이어질 틱 수. */
    public int ticksInLove() { return ticksInLove; }

    public void ticksInLove(int ticksInLove) { this.ticksInLove = ticksInLove; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
