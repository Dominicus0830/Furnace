// 플레이어가 화분에 꽃을 심거나 화분에서 꽃을 꺼내기 직전에 플레이어의 region 스레드에서 불린다(Paper PlayerFlowerPotManipulateEvent). 취소하면 화분이 그대로다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class PlayerFlowerPotManipulateEvent extends PlayerEvent implements Cancellable {

    private final BlockPos flowerpot;
    private final ItemStack item;
    private final boolean placing;
    private boolean cancelled;

    public PlayerFlowerPotManipulateEvent(Player player, BlockPos flowerpot, ItemStack item, boolean placing) {
        super(player);
        this.flowerpot = flowerpot;
        this.item = item;
        this.placing = placing;
    }

    /** 화분의 자리. */
    public BlockPos flowerpot() { return flowerpot; }

    /** 심거나 꺼내는 아이템. */
    public ItemStack item() { return item; }

    /** 심으면 참, 꺼내면 거짓. */
    public boolean placing() { return placing; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
