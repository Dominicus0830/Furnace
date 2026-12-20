// 종이 울려 습격자 하나를 빛나게 하기 직전(습격자마다) 그 블록의 region 스레드에서 불린다(Paper BellRevealRaiderEvent).
// 취소하면 그 습격자만 빛나지 않는다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class BellRevealRaiderEvent extends BlockEvent implements Cancellable {

    private final Entity raider;
    private boolean cancelled;

    public BellRevealRaiderEvent(String world, BlockPos pos, Entity raider) {
        super(world, pos);
        this.raider = raider;
    }

    public Entity raider() { return raider; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
