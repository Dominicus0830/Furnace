package com.destroystokyo.paper.event.player;

import org.jetbrains.annotations.NotNull;

import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus;

/**
 * Fired when a player boosts elytra flight with a firework
 */
public class PlayerElytraBoostEvent extends PlayerEvent implements Cancellable {



    private final ItemStack itemStack;
    private final Firework firework;
    private boolean consume = true;


    private boolean cancelled = false;



    /**
     * Get the firework itemstack used
     *
     * @return ItemStack of firework
     */
    @NotNull
    public ItemStack getItemStack() {
        return itemStack;
    }

    /**
     * Get the firework entity that was spawned
     *
     * @return Firework entity
     */
    @NotNull
    public Firework getFirework() {
        return firework;
    }

    /**
     * Get whether to consume the firework or not
     *
     * @return True to consume
     */
    public boolean shouldConsume() {
        return consume;
    }

    /**
     * Set whether to consume the firework or not
     *
     * @param consume {@code true} to consume
     */
    public void setShouldConsume(final boolean consume) {
        this.consume = consume;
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
    @Override
    public HandlerList getHandlers() {
        return handlers;
    }

    @NotNull
    public static HandlerList getHandlerList() {
        return handlers;
    }

    private static final HandlerList handlers = new HandlerList();

    public PlayerElytraBoostEvent(@NotNull Player player, @NotNull ItemStack itemStack, @NotNull Firework firework) {
        super(player);
        this.itemStack = itemStack;
        this.firework = firework;
    }
}
