package com.destroystokyo.paper.event.player;

import com.google.common.base.Preconditions;
import org.jetbrains.annotations.NotNull;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Paper PlayerJumpEvent: 점프 속도를 쓰기 전에, 취소하면 from 으로 되돌린다. */
public class PlayerJumpEvent extends PlayerEvent implements Cancellable {


    private Location from;
    private Location to;

    public PlayerJumpEvent(Player player, Location from, Location to) {
        super(player);
        this.from = from;
        this.to = to;
    }

    public Location getFrom() { return from; }

    public Location getTo() { return to; }

    /** 취소했을 때 되돌아갈 자리(좌표·시선만 쓰인다). */
    public void setFrom(Location from) { this.from = from; }

    /** Paper 처럼 값만 저장한다 — 취소하지 않으면 그냥 점프하고, 취소하면 from 으로 간다. */
    public void setTo(Location to) { this.to = to; }

    @Override
    public boolean isCancelled() { return cancelled; }

    /**
     * Sets the cancellation state of this event. A cancelled event will not
     * be executed in the server, but will still pass to other plugins
     * <p>
     * If a jump event is cancelled, the player will be moved or
     * teleported back to the Location as defined by getFrom(). This will not
     * fire an event
     *
     * @param cancel true if you wish to cancel this event
     */
    public void setCancelled(boolean cancel) {
        this.cancel = cancel;
    }

    private static final HandlerList handlers = new HandlerList();

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }

    private boolean cancel = false;

    private void validateLocation(Location loc) {
        Preconditions.checkArgument(loc != null, "Cannot use null location!");
        Preconditions.checkArgument(loc.getWorld() != null, "Cannot use location with null world!");
    }
}
