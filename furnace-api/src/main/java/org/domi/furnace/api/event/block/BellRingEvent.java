// 종이 울리기 직전(플레이어가 치거나 투사체가 맞거나 레드스톤 신호를 받을 때) 그 블록의 region 스레드에서 불린다(Bukkit/Paper BellRingEvent).
// 취소하면 울리지 않는다(소리·흔들림·통계 없음). entity 는 울린 쪽(없으면 null).
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class BellRingEvent extends BlockEvent implements Cancellable {

    private final String direction;
    private final Entity entity;
    private boolean cancelled;

    public BellRingEvent(String world, BlockPos pos, String direction, Entity entity) {
        super(world, pos);
        this.direction = direction;
        this.entity = entity;
    }

    /** 울리는 방향(north·up 등). */
    public String direction() { return direction; }

    /** 울린 엔티티(플레이어·투사체). 신호로 울렸으면 null. */
    public Entity entity() { return entity; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
