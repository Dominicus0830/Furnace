package com.destroystokyo.paper.event.entity;

import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityEvent;
import org.jetbrains.annotations.ApiStatus;

/**
 * Fired any time an entity is being removed from a world for any reason (including a chunk unloading).
 * Note: The entity is updated prior to this event being called, as such, the entity's world may not be equal to {@link #getWorld()}.
 */
public class EntityRemoveFromWorldEvent extends EntityEvent {









    @NotNull
    public HandlerList getHandlers() {
        return handlers;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return handlers;
    }

    public EntityRemoveFromWorldEvent(@NotNull Entity entity) {
        super(entity);
    }

    private static final HandlerList handlers = new HandlerList();
}
