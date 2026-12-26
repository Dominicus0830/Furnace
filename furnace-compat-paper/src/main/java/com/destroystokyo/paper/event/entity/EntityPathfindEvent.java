package com.destroystokyo.paper.event.entity;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityEvent;

/** 몹이 길을 찾기 직전(Paper — 취소하면 길을 만들지 않는다). Furnace 서버는 아직 이 이벤트를 내지 않는다(플러그인이 직접 만들고 부르는 것은 된다). */
public class EntityPathfindEvent extends EntityEvent implements Cancellable {



    private final Entity targetEntity;

    private boolean cancelled = false;

    public EntityPathfindEvent(Entity entity, Location location, Entity targetEntity) {
        super(entity);
        this.location = location;
        this.targetEntity = targetEntity;
    }

    @Override
    public Entity getEntity() { return entity; }

    /** 쫓는 엔티티(칸으로 가면 null). */
    public Entity getTargetEntity() { return targetEntity; }

    /** 가려는 자리. */
    public Location getLoc() { return location; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { cancelled = cancel; }

    @NotNull
    public HandlerList getHandlers() {
        return handlers;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return handlers;
    }

    @NotNull private final Location loc;

    private static final HandlerList handlers = new HandlerList();
}
