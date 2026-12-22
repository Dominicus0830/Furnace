// 진동을 듣는 곳(스컬크 감지체·비명체·워든·알레이)이 게임 이벤트를 받기 직전에, 듣는 쪽 region 스레드에서 불린다(Paper BlockReceiveGameEvent).
// 받을 수 없는 이벤트는 취소된 채로 불리며, 취소를 풀면 받는다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class BlockReceiveGameEvent extends BlockEvent implements Cancellable {

    private final String event;
    private final Entity entity;
    private boolean cancelled;

    public BlockReceiveGameEvent(String world, BlockPos pos, String event, Entity entity, boolean cancelled) {
        super(world, pos);
        this.event = event;
        this.entity = entity;
        this.cancelled = cancelled;
    }

    /** 게임 이벤트 이름(minecraft:step 등). */
    public String event() { return event; }

    /** 일으킨 엔티티(없으면 null). */
    public Entity entity() { return entity; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
