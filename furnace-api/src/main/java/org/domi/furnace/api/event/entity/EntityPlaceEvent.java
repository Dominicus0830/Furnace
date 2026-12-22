// 플레이어가 아이템으로 개체(갑옷 거치대·보트·광산 수레·엔드 수정)를 놓기 직전에 불린다. 취소하면 놓이지 않고 아이템도 그대로다. entity() 가 놓일 개체다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class EntityPlaceEvent extends EntityEvent implements Cancellable {

    private final Player player;

    private final BlockPos block;
    private final String blockFace;
    private final boolean mainHand;

    public EntityPlaceEvent(Entity entity, Player player, BlockPos block, String blockFace, boolean mainHand) {
        super(entity);
        this.player = player;
        this.block = block;
        this.blockFace = blockFace;
        this.mainHand = mainHand;
    }

    /** 누른 칸(개체의 월드). */
    public BlockPos block() { return block; }

    /** 누른 면: down/up/north/south/west/east. */
    public String blockFace() { return blockFace; }

    public boolean isMainHand() { return mainHand; }

    public Player player() { return player; }

    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
