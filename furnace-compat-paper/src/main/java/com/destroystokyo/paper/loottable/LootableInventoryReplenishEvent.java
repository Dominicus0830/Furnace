package com.destroystokyo.paper.loottable;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Paper 1.21.1 LootableInventoryReplenishEvent: 다시 채울 때가 된 전리품 용기를 플레이어가 열어 다시 채우기 직전. 털 수 없는 플레이어면 취소된 채로 시작. */
public class LootableInventoryReplenishEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private final LootableInventory inventory;
    private boolean cancelled;

    public LootableInventoryReplenishEvent(final Player player, final LootableInventory inventory) {
        super(player);
        this.inventory = inventory;
    }

    public LootableInventory getInventory() { return this.inventory; }

    @Override
    public boolean isCancelled() { return this.cancelled; }

    @Override
    public void setCancelled(final boolean cancel) { this.cancelled = cancel; }

    @Override
    public HandlerList getHandlers() { return HANDLER_LIST; }

    public static HandlerList getHandlerList() { return HANDLER_LIST; }
}
