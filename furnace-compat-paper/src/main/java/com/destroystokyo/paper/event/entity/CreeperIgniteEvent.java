package com.destroystokyo.paper.event.entity;

import org.jetbrains.annotations.NotNull;

import org.bukkit.entity.Creeper;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityEvent;

/** 크리퍼 점화 상태가 바뀌기 직전(Paper). 취소하면 그대로, ignited 를 바꾸면 그 값이 된다. */
public class CreeperIgniteEvent extends EntityEvent implements Cancellable {



    private boolean ignited;


    public CreeperIgniteEvent(Creeper creeper, boolean ignited) {
        super(creeper);
        this.ignited = ignited;
    }

    @Override
    public Creeper getEntity() { return (Creeper) entity; }

    public boolean isIgnited() { return ignited; }

    public void setIgnited(boolean ignited) { this.ignited = ignited; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { cancelled = cancel; }

    @NotNull
    @Override
    public HandlerList getHandlers() {
        return handlers;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return handlers;
    }

    private static final HandlerList handlers = new HandlerList();

    private boolean canceled;
}
