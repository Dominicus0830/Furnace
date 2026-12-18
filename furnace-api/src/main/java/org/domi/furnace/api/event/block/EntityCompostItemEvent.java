// 엔티티(플레이어·주민 포함)가 퇴비통에 퇴비 아이템을 넣을 때 블록의 region 스레드에서 불린다(Paper EntityCompostItemEvent).
// 취소하면 아이템도 퇴비통도 그대로다. 그 밖에는 CompostItemEvent 와 같다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class EntityCompostItemEvent extends CompostItemEvent implements Cancellable {

    private final Entity entity;
    private boolean cancelled;

    public EntityCompostItemEvent(String world, BlockPos pos, Entity entity, ItemStack item, boolean willRaiseLevel) {
        super(world, pos, item, willRaiseLevel);
        this.entity = entity;
    }

    public Entity entity() { return entity; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
