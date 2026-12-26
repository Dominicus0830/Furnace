package io.papermc.paper.event.player;

import org.jetbrains.annotations.NotNull;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * Called when the player is attempting to rename a mob
 */
public class PlayerNameEntityEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private LivingEntity entity;
    private @Nullable Component name;
    private boolean persistent;

    private boolean cancelled;

    @ApiStatus.Internal
    public PlayerNameEntityEvent(final Player player, final LivingEntity entity, final Component name, final boolean persistent) {
        super(player);
        this.entity = entity;
        this.name = name;
        this.persistent = persistent;
    }

    /**
     * Gets the name to be given to the entity.
     * @return the name
     */
    @Nullable
    public Component getName() {
        return name;
    }

    /**
     * Sets the name to be given to the entity.
     *
     * @param name the name
     */
    public void setName(final @Nullable Component name) {
        this.name = name;
    }

    /**
     * Gets the entity involved in this event.
     *
     * @return the entity
     */
    @NotNull
    public LivingEntity getEntity() {
        return entity;
    }

    /**
     * Sets the entity involved in this event.
     *
     * @param entity the entity
     */
    public void setEntity(final LivingEntity entity) {
        this.entity = entity;
    }

    /**
     * Gets whether this will set the mob to be persistent.
     *
     * @return persistent
     */
    public boolean isPersistent() {
        return persistent;
    }

    /**
     * Sets whether this will set the mob to be persistent.
     *
     * @param persistent persistent
     */
    public void setPersistent(final boolean persistent) {
        this.persistent = persistent;
    }

    /**
     * Gets the cancellation state of this event. A cancelled event will not
     * be executed in the server, but will still pass to other plugins
     *
     * @return true if this event is cancelled
     */
    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(final boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLER_LIST;
    }

    public static HandlerList getHandlerList() {
        return HANDLER_LIST;
    }
}
