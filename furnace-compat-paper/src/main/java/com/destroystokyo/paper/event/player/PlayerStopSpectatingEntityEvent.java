package com.destroystokyo.paper.event.player;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/** Paper: 관전자가 엔티티 시점에서 자기 시점으로 돌아오기 직전. 취소하면 시점 그대로. */
public class PlayerStopSpectatingEntityEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList handlers = new HandlerList();

    private final Entity spectatorTarget;
    private boolean cancelled;

    public PlayerStopSpectatingEntityEvent(@NotNull Player player, @NotNull Entity spectatorTarget) {
        super(player);
        this.spectatorTarget = spectatorTarget;
    }

    @NotNull
    public Entity getSpectatorTarget() { return spectatorTarget; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }

    @NotNull
    @Override
    public HandlerList getHandlers() { return handlers; }

    @NotNull
    public static HandlerList getHandlerList() { return handlers; }
}
