// 서명된 책을 들고 사용해 읽기 화면이 열리기 직전에 불린다. 취소하면 열리지 않는다. 책 덮기는 클라이언트가 알리지 않아 이벤트가 없다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerOpenBookEvent extends PlayerEvent implements Cancellable {

    private final Hand hand;
    private final ItemStack book;

    public PlayerOpenBookEvent(Player player, Hand hand, ItemStack book) {
        super(player);
        this.hand = hand;
        this.book = book;
    }

    public Hand hand() { return hand; }

    public ItemStack book() { return book; }

    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
