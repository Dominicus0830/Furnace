package com.destroystokyo.paper.event.entity;

import org.bukkit.entity.Creeper;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityEvent;

/** 크리퍼 점화 상태가 바뀌기 직전(Paper). 취소하면 그대로, ignited 를 바꾸면 그 값이 된다. */
public class CreeperIgniteEvent extends EntityEvent implements Cancellable {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private boolean ignited;
    private boolean cancelled;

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

    @Override
    public HandlerList getHandlers() { return HANDLER_LIST; }

    public static HandlerList getHandlerList() { return HANDLER_LIST; }
}
