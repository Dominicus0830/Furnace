package io.papermc.paper.event.block;

import org.jetbrains.annotations.NotNull;

import org.bukkit.block.Block;
import org.bukkit.event.HandlerList;
import org.bukkit.event.block.BlockEvent;
import org.jetbrains.annotations.ApiStatus;

/**
 * Called when a block tries to dispense an item, but its inventory is empty.
 */
public class BlockFailedDispenseEvent extends BlockEvent {



    private boolean shouldPlayEffect = true;

    @ApiStatus.Internal
    public BlockFailedDispenseEvent(final Block theBlock) {
        super(theBlock);
    }

    /**
     * @return if the effect should be played
     */
    public boolean shouldPlayEffect() {
        return this.shouldPlayEffect;
    }

    /**
     * Sets if the effect for empty dispensers should be played
     *
     * @param playEffect if the effect should be played
     */
    public void shouldPlayEffect(final boolean playEffect) {
        this.shouldPlayEffect = playEffect;
    }

    /**
     * @return {@link #shouldPlayEffect()}
     */
    @Override
    public boolean callEvent() {
        super.callEvent();
        return this.shouldPlayEffect();
    }

    @Override
    public @NotNull
    HandlerList getHandlers() {
        return handlers;
    }

    public static @NotNull
    HandlerList getHandlerList() {
        return handlers;
    }

    private static final HandlerList handlers = new HandlerList();
}
