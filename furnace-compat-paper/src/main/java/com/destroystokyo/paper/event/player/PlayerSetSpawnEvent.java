package com.destroystokyo.paper.event.player;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** 리스폰 지점이 바뀌기 직전(Paper 1.21.1 과 같다). PlayerSpawnChangeEvent 의 결과로 시작하고, 끝난 값이 적용된다. */
public class PlayerSetSpawnEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final Cause cause;
    private Location location;
    private boolean forced;
    private boolean notifyPlayer;
    private Component notification;
    private boolean cancelled;

    public PlayerSetSpawnEvent(@NotNull Player who, @NotNull Cause cause, @Nullable Location location, boolean forced, boolean notifyPlayer, @Nullable Component notification) {
        super(who);
        this.cause = cause;
        this.location = location;
        this.forced = forced;
        this.notifyPlayer = notifyPlayer;
        this.notification = notification;
    }

    public Cause getCause() { return cause; }

    /** 새 리스폰 지점. null 이면 지운다. */
    public Location getLocation() { return location; }

    public void setLocation(Location location) { this.location = location; }

    public boolean isForced() { return forced; }

    public void setForced(boolean forced) { this.forced = forced; }

    public boolean willNotifyPlayer() { return notifyPlayer; }

    public void setNotifyPlayer(boolean notifyPlayer) { this.notifyPlayer = notifyPlayer; }

    public Component getNotification() { return notification; }

    public void setNotification(Component notification) { this.notification = notification; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }

    @Override
    public HandlerList getHandlers() { return HANDLER_LIST; }

    public static HandlerList getHandlerList() { return HANDLER_LIST; }

    public enum Cause { BED, RESPAWN_ANCHOR, PLAYER_RESPAWN, COMMAND, PLUGIN, UNKNOWN }
}
