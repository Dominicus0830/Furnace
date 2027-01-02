// 플레이어가 가운데 버튼으로 인벤토리의 아이템을 손에 드는 순간 플레이어의 region 스레드에서 불린다(Paper PlayerPickItemEvent). 취소하면 아무것도 옮기지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.world.BlockPos;

public final class PlayerPickItemEvent extends PlayerEvent implements Cancellable {

    private int targetSlot;
    private int sourceSlot;
    private final BlockPos block;
    private final Entity entity;
    private final boolean includeData;
    private boolean cancelled;

    public PlayerPickItemEvent(Player player, int targetSlot, int sourceSlot, BlockPos block, Entity entity, boolean includeData) {
        super(player);
        this.block = block;
        this.entity = entity;
        this.includeData = includeData;
        this.targetSlot = targetSlot;
        this.sourceSlot = sourceSlot;
    }

    /** 고른 블록의 자리. 엔티티를 골랐으면 null. */
    public BlockPos block() { return block; }

    /** 고른 엔티티. 블록을 골랐으면 null. */
    public Entity entity() { return entity; }

    /** 크리에이티브에서 Ctrl 을 눌러 데이터까지 실어 달라고 했으면 참. */
    public boolean includeData() { return includeData; }

    /** 아이템이 올 단축 칸(0~8). */
    public int targetSlot() { return targetSlot; }

    public void targetSlot(int targetSlot) { this.targetSlot = targetSlot; }

    /** 아이템이 있는 인벤토리 칸(0~35). 인벤토리에 없으면 -1 이고, 그때 크리에이티브면 새로 만들어 손에 든다. */
    public int sourceSlot() { return sourceSlot; }

    public void sourceSlot(int sourceSlot) { this.sourceSlot = sourceSlot; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
