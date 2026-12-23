// 플레이어가 아닌 엔티티가 몸으로 블록을 건드려 작동시킬 때 그 블록을 가진 region 스레드에서 불린다(Paper EntityInteractEvent). 압력판·철사 덫, 밭 밟기,
// 레드스톤 광석, 스컬크 감지체, 큰 흘림잎, 거북 알, 화살이 누르는 나무 버튼, 주민이 여는 문, 좀비가 짓밟는 거북 알이다.
// 취소하면 그 일이 일어나지 않는다(압력판은 누르지 않은 것으로 센다). 플레이어가 밟을 때는 PlayerInteractEvent(PHYSICAL).
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class EntityInteractEvent extends EntityEvent implements Cancellable {

    private final String world;
    private final BlockPos block;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public EntityInteractEvent(Entity entity, String world, BlockPos block) {
        super(entity);
        this.world = world;
        this.block = block;
    }

    public String world() { return world; }

    /** 밟힌 블록. */
    public BlockPos block() { return block; }
}
