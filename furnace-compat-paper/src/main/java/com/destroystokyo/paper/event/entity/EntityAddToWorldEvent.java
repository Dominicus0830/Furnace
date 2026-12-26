package com.destroystokyo.paper.event.entity;

import org.bukkit.event.Event;
import org.jetbrains.annotations.NotNull;

import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityEvent;
import org.jetbrains.annotations.ApiStatus;

/**
 * Fired any time an entity is being added to the world for any reason (including a chunk loading).
 * <p>
 * Not to be confused with {@link CreatureSpawnEvent}
 */
public class EntityAddToWorldEvent extends EntityEvent {









    @NotNull
    public HandlerList getHandlers() {
        return handlers;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return handlers;
    }

    public EntityAddToWorldEvent(@NotNull Entity entity) {
        super(entity);
    }

    private static final HandlerList handlers = new HandlerList();
}
