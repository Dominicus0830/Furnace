package org.bukkit.event.player;

import org.jetbrains.annotations.ApiStatus; // api-copy:import
import org.jspecify.annotations.NullMarked; // api-copy:import
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Called when a player discovers a new recipe in the recipe book.
 */
public class PlayerRecipeDiscoverEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList handlers = new HandlerList();

    private boolean cancel = false;
    private final NamespacedKey recipe;

    public PlayerRecipeDiscoverEvent(@NotNull Player who, @NotNull NamespacedKey recipe) {
        super(who);
        this.recipe = recipe;
    }

    /**
     * Get the namespaced key of the discovered recipe.
     *
     * @return the discovered recipe
     */
    @NotNull
    public NamespacedKey getRecipe() {
        return recipe;
    }

    @Override
    public boolean isCancelled() {
        return cancel;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancel = cancel;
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

    // api-copy:begin m38
    @ApiStatus.Internal
    public PlayerRecipeDiscoverEvent(Player player, NamespacedKey recipe, boolean showNotification) {
        super(player);
        this.recipe = recipe;
        this.showNotification = showNotification;
    }
    // api-copy:end m38

    // api-copy:begin m39
    /**
     * Get if the player should be notified (toast) of the discovery.
     *
     * @return true if the player should be notified
     */
    public boolean shouldShowNotification() {
        return this.showNotification;
    }
    // api-copy:end m39

    // api-copy:begin m40
    /**
     * Set if the player should be notified (toast) of the discovery.
     *
     * @param showNotification true if the player should be notified
     */
    public void shouldShowNotification(boolean showNotification) {
        this.showNotification = showNotification;
    }
    // api-copy:end m40
}
