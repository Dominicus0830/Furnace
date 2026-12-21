// 플레이어가 독서대 화면의 "이전/다음 쪽" 버튼을 눌러 쪽이 바뀌기 직전에 불린다(Paper PlayerLecternPageChangeEvent). 취소하면 쪽이 그대로다.
// newPage 를 바꾸면 그 쪽으로 간다. 쪽 번호를 직접 고르는 버튼(책 안 쪽 클릭)에는 불리지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class PlayerLecternPageChangeEvent extends PlayerEvent implements Cancellable {

    public enum Direction { LEFT, RIGHT }

    private final String world;
    private final BlockPos lectern;
    private final ItemStack book;
    private final Direction direction;
    private final int oldPage;
    private int newPage;
    private boolean cancelled;

    public PlayerLecternPageChangeEvent(Player player, String world, BlockPos lectern, ItemStack book, Direction direction, int oldPage, int newPage) {
        super(player);
        this.world = world;
        this.lectern = lectern;
        this.book = book;
        this.direction = direction;
        this.oldPage = oldPage;
        this.newPage = newPage;
    }

    public String world() { return world; }

    public BlockPos lectern() { return lectern; }

    /** 독서대 위 책. */
    public ItemStack book() { return book; }

    public Direction direction() { return direction; }

    public int oldPage() { return oldPage; }

    public int newPage() { return newPage; }

    public void setNewPage(int newPage) { this.newPage = newPage; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
