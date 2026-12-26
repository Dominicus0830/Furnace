package org.bukkit.event.block;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import org.bukkit.ExplosionResult;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

/** 블록이 터진다(침대·리스폰 정박기). blockList() 를 고치면 서버가 따른다. setYield 는 서버가 적용하지 않는다. */
public class BlockExplodeEvent extends BlockEvent implements Cancellable {

    private static final HandlerList handlers = new HandlerList();

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }

    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }
    private final List<Block> blocks;
    private float yield;







    // Paper start
    /**
     * Get a capture of the block that directly caused
     * the explosion, like a bed or respawn anchor. This
     * block state is not placed so {@link org.bukkit.block.BlockState#isPlaced}
     * will be false.
     * <p>
     * Can be null if no block directly caused the explosion.
     *
     * @return the exploded block state or null if not applicable
     */
    public @org.jetbrains.annotations.Nullable org.bukkit.block.BlockState getExplodedBlockState() {
        return this.explodedBlockState;
    }

    public List<Block> blockList() { return blocks; }

    public float getYield() { return yield; }

    public void setYield(float yield) { this.yield = yield; }

    private final org.bukkit.block.BlockState explodedBlockState;

    @Deprecated @io.papermc.paper.annotation.DoNotUse // Paper
    public BlockExplodeEvent(@NotNull final Block what, @NotNull final List<Block> blocks, final float yield) {
        // Paper start
        this(what, blocks, yield, null);
    }

    @org.jetbrains.annotations.ApiStatus.Internal
    public BlockExplodeEvent(@NotNull final Block what, @NotNull final List<Block> blocks, final float yield, @org.jetbrains.annotations.Nullable org.bukkit.block.BlockState explodedBlockState) {
        // Paper end
        super(what);
        this.blocks = blocks;
        this.yield = yield;
        this.cancel = false;
        this.explodedBlockState = explodedBlockState; // Paper
    }
}
