// 불 켜진 양초·양초 케이크가 꺼지기 직전(손·물·폭발) 블록의 region 스레드에서 불린다. 취소하면 켜진 채다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class BlockExtinguishEvent extends BlockEvent implements Cancellable {

    private final Player player;

    public BlockExtinguishEvent(String world, BlockPos pos, Player player) {
        super(world, pos);
        this.player = player;
    }

    /** 끈 플레이어. 없으면 null. */
    public Player player() { return player; }

    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
