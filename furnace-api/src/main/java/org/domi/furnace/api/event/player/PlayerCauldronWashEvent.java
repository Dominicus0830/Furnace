// 플레이어가 물 가마솥에 아이템(가죽 갑옷·깃발·셜커 상자)을 씻기 직전에 불린다. 취소하면 아이템과 물이 그대로다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class PlayerCauldronWashEvent extends PlayerEvent implements Cancellable {

    private final BlockPos pos;
    private final ItemStack item;

    public PlayerCauldronWashEvent(Player player, BlockPos pos, ItemStack item) {
        super(player);
        this.pos = pos;
        this.item = item;
    }

    /** 가마솥 위치(플레이어의 월드). */
    public BlockPos pos() { return pos; }

    /** 씻기 전 아이템. */
    public ItemStack item() { return item; }

    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
