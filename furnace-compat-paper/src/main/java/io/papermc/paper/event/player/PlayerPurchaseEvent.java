package io.papermc.paper.event.player;

import java.util.Objects;
import org.jetbrains.annotations.NotNull;

import com.google.common.base.Preconditions;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.inventory.MerchantRecipe;
import org.jetbrains.annotations.ApiStatus;

/**
 * Called when a player trades with a standalone merchant GUI.
 */
public class PlayerPurchaseEvent extends PlayerEvent implements Cancellable {



    private boolean rewardExp;
    private boolean increaseTradeUses;
    private MerchantRecipe trade;

    private boolean cancelled;

    public PlayerPurchaseEvent(@NotNull Player player,
                               @NotNull MerchantRecipe trade,
                               boolean rewardExp,
                               boolean increaseTradeUses) {
        super(Objects.requireNonNull(player, "Player cannot be null!"));
        setTrade(trade);
        this.rewardExp = rewardExp;
        this.increaseTradeUses = increaseTradeUses;
    }

    /**
     * Gets the associated trade with this event
     *
     * @return the trade
     */
    public MerchantRecipe getTrade() {
        return this.trade;
    }

    /**
     * Sets the trade. This is then used to determine the next prices
     * @param trade the trade to use
     */
    public void setTrade(@NotNull MerchantRecipe trade) {
        this.trade = Objects.requireNonNull(trade, "Trade cannot be null!");
    }

    /**
     * @return will trade try to reward exp
     */
    public boolean isRewardingExp() {
        return this.rewardExp;
    }

    /**
     * Sets whether the trade will try to reward exp
     *
     * @param rewardExp try to reward exp
     */
    public void setRewardExp(final boolean rewardExp) {
        this.rewardExp = rewardExp;
    }

    /**
     * @return whether the trade will count as a use of the trade
     */
    public boolean willIncreaseTradeUses() {
        return this.increaseTradeUses;
    }

    /**
     * Sets whether the trade will count as a use
     *
     * @param increaseTradeUses {@code true} to count, {@code false} otherwise
     */
    public void setIncreaseTradeUses(final boolean increaseTradeUses) {
        this.increaseTradeUses = increaseTradeUses;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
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
