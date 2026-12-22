// 엔티티나 플레이어의 몸이 닿으면 일이 생기는 블록(불, 압력판, 선인장, 거미줄, 문, 깔때기 등) 안에 있을 때 칸마다 엔티티의 region 스레드에서 불린다(Paper EntityInsideBlockEvent).
// 취소하면 그 블록이 이번에 하려던 일(피해, 눌림, 느려짐 등)이 일어나지 않는다. 플레이어의 느려짐은 클라이언트가 스스로 계산하므로 막지 못한다.
// 듣는 플러그인이 없으면 서버는 이 이벤트를 만들지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class EntityInsideBlockEvent extends EntityEvent implements Cancellable {

    private final BlockPos block;
    private boolean cancelled;

    public EntityInsideBlockEvent(Entity entity, BlockPos block) {
        super(entity);
        this.block = block;
    }

    /** 몸이 닿은 블록의 자리. */
    public BlockPos block() { return block; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
