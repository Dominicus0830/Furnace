package org.bukkit.event.block;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

public class BlockBreakEvent extends BlockEvent implements Cancellable {

    private final Player player;
    private boolean cancelled;

    public BlockBreakEvent(Block theBlock, Player player) {
        super(theBlock);
        this.player = player;
    }

    public Player getPlayer() { return player; }

    private boolean dropItems = true;
    private int expToDrop;

    /** Paper: 거짓이면 아이템을 떨구지 않고 BlockDropItemEvent 도 부르지 않는다(기본 참). */
    public boolean isDropItems() { return dropItems; }

    public void setDropItems(boolean dropItems) { this.dropItems = dropItems; }

    /** 부순 뒤 뽑을 경험치 구슬의 양(서버가 크리에이티브가 아니고 맞는 도구일 때 미리 채운다). */
    public int getExpToDrop() { return expToDrop; }

    public void setExpToDrop(int exp) { this.expToDrop = exp; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }

    private static final HandlerList handlers = new HandlerList();

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }
}
