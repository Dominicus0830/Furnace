package org.bukkit.event.player;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

/** 리스폰 지점이 바뀌기 직전(Paper 1.21.1 과 같다). 이 이벤트가 다 돈 뒤 그 결과로 Paper PlayerSetSpawnEvent 가 불린다. */
public class PlayerSpawnChangeEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList handlers = new HandlerList();
    private final Cause cause;
    private Location newSpawn;
    private boolean forced;
    private boolean cancelled;

    public PlayerSpawnChangeEvent(Player player, Location newSpawn, boolean forced, Cause cause) {
        super(player);
        this.newSpawn = newSpawn;
        this.cause = cause;
        this.forced = forced;
    }

    public Cause getCause() { return cause; }

    public boolean isForced() { return forced; }

    public void setForced(boolean forced) { this.forced = forced; }

    public Location getNewSpawn() { return newSpawn; }

    public void setNewSpawn(Location newSpawn) { this.newSpawn = newSpawn; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }

    public enum Cause { COMMAND, BED, RESPAWN_ANCHOR, PLUGIN, RESET, UNKNOWN }
}
