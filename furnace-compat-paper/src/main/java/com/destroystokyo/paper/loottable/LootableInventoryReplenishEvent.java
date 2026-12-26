package com.destroystokyo.paper.loottable;

import org.jetbrains.annotations.NotNull;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Paper 1.21.1 LootableInventoryReplenishEvent: 다시 채울 때가 된 전리품 용기를 플레이어가 열어 다시 채우기 직전. 털 수 없는 플레이어면 취소된 채로 시작. */
public class LootableInventoryReplenishEvent extends PlayerEvent implements Cancellable {



    private final LootableInventory inventory;
    private boolean cancelled = false;

    public LootableInventoryReplenishEvent(final Player player, final LootableInventory inventory) {
        super(player);
        this.inventory = inventory;
    }

    @NotNull
    public LootableInventory getInventory() {
        return inventory;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        cancelled = cancel;
    }

    @NotNull
    public HandlerList getHandlers() {
        return handlers;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return handlers;
    }

    private static final HandlerList handlers = new HandlerList();
}
