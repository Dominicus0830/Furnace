package org.bukkit.event.world;

import org.bukkit.Chunk;
import org.bukkit.event.HandlerList;

public class ChunkUnloadEvent extends ChunkEvent {

    private boolean saveChunk;

    public ChunkUnloadEvent(Chunk chunk) { this(chunk, true); }

    public ChunkUnloadEvent(Chunk chunk, boolean save) {
        super(chunk);
        this.saveChunk = save;
    }

    /** 이 청크를 내리면서 저장하는가. */
    public boolean isSaveChunk() { return saveChunk; }

    public void setSaveChunk(boolean saveChunk) { this.saveChunk = saveChunk; }

    private static final HandlerList handlers = new HandlerList();

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }
}
