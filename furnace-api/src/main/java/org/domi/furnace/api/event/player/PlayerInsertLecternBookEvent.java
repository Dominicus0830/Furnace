// 플레이어가 책을 독서대에 올리기 직전(빈 독서대, 올릴 수 있는 책)에 불린다(Paper PlayerInsertLecternBookEvent). 취소하면 올리지 않는다.
// book 을 바꾸면 그 책이 독서대에 올라가고 손의 책은 한 권 줄어든다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class PlayerInsertLecternBookEvent extends PlayerEvent implements Cancellable {

    private final String world;
    private final BlockPos lectern;
    private ItemStack book;
    private boolean cancelled;

    public PlayerInsertLecternBookEvent(Player player, String world, BlockPos lectern, ItemStack book) {
        super(player);
        this.world = world;
        this.lectern = lectern;
        this.book = book;
    }

    public String world() { return world; }

    public BlockPos lectern() { return lectern; }

    /** 올릴 책(한 권). */
    public ItemStack book() { return book; }

    public void setBook(ItemStack book) { this.book = book; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
