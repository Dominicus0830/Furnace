// 전리품 용기를 다시 채우기 직전(Paper LootableInventoryReplenishEvent 와 같은 자리). lootables.auto-replenish 가 켜져 있고
// 다음 채우기 때가 지난 용기를 플레이어가 열 때만 불린다. 그 플레이어가 털 수 없으면(이미 털어 감) 취소된 채로 시작한다.
// 취소하면 채우지 않는다. 용기를 가진 스레드(블록·엔티티의 region)에서 불린다.
package org.domi.furnace.api.event.world;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class LootableReplenishEvent extends WorldEvent implements Cancellable {

    private final Player player;
    private final BlockPos containerBlock;
    private final Entity containerEntity;
    private boolean cancelled;

    /**
     * @param containerBlock 블록 용기면 그 칸(아니면 null)
     * @param containerEntity 상자 수레·상자 배면 그 엔티티(아니면 null)
     * @param cancelled 시작 상태 — 플레이어가 털 수 없으면 true
     */
    public LootableReplenishEvent(String world, Player player, BlockPos containerBlock, Entity containerEntity, boolean cancelled) {
        super(world);
        this.player = player;
        this.containerBlock = containerBlock;
        this.containerEntity = containerEntity;
        this.cancelled = cancelled;
    }

    public Player player() { return player; }

    public BlockPos containerBlock() { return containerBlock; }

    public Entity containerEntity() { return containerEntity; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
