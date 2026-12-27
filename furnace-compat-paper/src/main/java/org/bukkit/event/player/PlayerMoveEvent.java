package org.bukkit.event.player;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

public class PlayerMoveEvent extends PlayerEvent implements Cancellable {

    private boolean cancelled;
    private Location from;
    private Location to;

    public PlayerMoveEvent(Player player, Location from, Location to) {
        super(player);
        this.from = from;
        this.to = to;
    }

    public Location getFrom() { return from; }

    public Location getTo() { return to; }

    /** 도착 위치를 바꾼다 — 취소하지 않으면 서버가 그 자리로 텔레포트(UNKNOWN)시킨다(Paper PlayerMoveEvent#setTo). */
    public void setTo(Location to) { this.to = to; }

    /** Paper 처럼 이벤트의 값만 바꾼다(취소 때 되돌아가는 자리는 서버가 가진 원래 위치). */
    public void setFrom(Location from) {
        com.google.common.base.Preconditions.checkArgument(from != null, "Cannot use null from location!");
        com.google.common.base.Preconditions.checkArgument(from.getWorld() != null, "Cannot use from location with null world!");
        this.from = from;
    }

    public boolean hasChangedPosition() {
        return from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ();
    }

    public boolean hasExplicitlyChangedPosition() { return hasChangedPosition(); }

    public boolean hasChangedBlock() {
        return from.getBlockX() != to.getBlockX() || from.getBlockY() != to.getBlockY() || from.getBlockZ() != to.getBlockZ();
    }

    public boolean hasChangedOrientation() { return from.getYaw() != to.getYaw() || from.getPitch() != to.getPitch(); }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }

    private static final HandlerList handlers = new HandlerList();

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }

    /**
     * Check if the player has moved to a new block in the event, disregarding a possible world change
     *
     * @return whether the player has moved to a new block or not
     */
    public boolean hasExplicitlyChangedBlock() {
        return from.getBlockX() != to.getBlockX() || from.getBlockY() != to.getBlockY() || from.getBlockZ() != to.getBlockZ();
    }
}
