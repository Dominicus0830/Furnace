package com.destroystokyo.paper.event.entity;

import org.jetbrains.annotations.NotNull;

import com.google.common.collect.ImmutableList;
import java.util.List;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.SkeletonHorse;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityEvent;
import org.jetbrains.annotations.ApiStatus;

/**
 * Event called when a player gets close to a skeleton horse and triggers the lightning trap
 */
public class SkeletonHorseTrapEvent extends EntityEvent implements Cancellable {



    private final List<HumanEntity> eligibleHumans;
    private boolean cancelled;

    @Deprecated
    @ApiStatus.Internal
    public SkeletonHorseTrapEvent(final SkeletonHorse horse) {
        this(horse, ImmutableList.of());
    }

    @ApiStatus.Internal
    public SkeletonHorseTrapEvent(final SkeletonHorse horse, final List<HumanEntity> eligibleHumans) {
        super(horse);
        this.eligibleHumans = eligibleHumans;
    }

    @Override
    public SkeletonHorse getEntity() {
        return (SkeletonHorse) super.getEntity();
    }

    @NotNull
    public List<HumanEntity> getEligibleHumans() {
        return eligibleHumans;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(final boolean cancel) {
        this.cancelled = cancel;
    }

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
}

