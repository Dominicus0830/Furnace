package com.destroystokyo.paper.event.player;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Paper PlayerJumpEvent: 점프 속도를 쓰기 전에, 취소하면 from 으로 되돌린다. */
public class PlayerJumpEvent extends PlayerEvent implements Cancellable {

    private boolean cancelled;
    private Location from;
    private Location to;

    public PlayerJumpEvent(Player player, Location from, Location to) {
        super(player);
        this.from = from;
        this.to = to;
    }

    public Location getFrom() { return from; }

    public Location getTo() { return to; }

    /** Furnace 는 되돌릴 자리를 바꾸는 것을 아직 받지 않는다 — 취소(되돌리기)만 된다. */
    public void setFrom(Location from) {
        throw new org.domi.furnace.compat.paper.UnsupportedFeature("PlayerJumpEvent#setFrom", "the origin of a jump event cannot be changed");
    }

    public void setTo(Location to) {
        throw new org.domi.furnace.compat.paper.UnsupportedFeature("PlayerJumpEvent#setTo", "the destination of a jump event cannot be changed");
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }

    private static final HandlerList handlers = new HandlerList();

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }
}
