package com.destroystokyo.paper.event.entity;

import org.bukkit.Material;
import org.jetbrains.annotations.NotNull;

import org.bukkit.entity.Witch;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityEvent;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus;

import org.jetbrains.annotations.Nullable;

public class WitchReadyPotionEvent extends EntityEvent implements Cancellable {



    private @Nullable ItemStack potion;
    private boolean cancelled = false;

    @ApiStatus.Internal
    public WitchReadyPotionEvent(final Witch witch, final @Nullable ItemStack potion) {
        super(witch);
        this.potion = potion;
    }

    @Override
    public Witch getEntity() {
        return (Witch) super.getEntity();
    }

    /**
     * @return the potion the witch is readying to use
     */
    @Nullable
    public ItemStack getPotion() {
        return potion;
    }

    /**
     * Sets the potion the which is going to hold and use
     *
     * @param potion The potion
     */
    public void setPotion(final @Nullable ItemStack potion) {
        this.potion = potion != null ? potion.clone() : null;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        cancelled = cancel;
    }

    @NotNull
    public HandlerList getHandlers() {
        return handlers;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return handlers;
    }

    /**
     * Fires the event, returning the desired potion, or air of cancelled
     * @param witch the witch whom is readying to use a potion
     * @param potion the potion to be used
     * @return The ItemStack to be used
     */
    @Nullable
    public static ItemStack process(@NotNull Witch witch, @Nullable ItemStack potion) {
        WitchReadyPotionEvent event = new WitchReadyPotionEvent(witch, potion);
        if (!event.callEvent() || event.getPotion() == null) {
            return new ItemStack(Material.AIR);
        }
        return event.getPotion();
    }

    private static final HandlerList handlers = new HandlerList();
}
