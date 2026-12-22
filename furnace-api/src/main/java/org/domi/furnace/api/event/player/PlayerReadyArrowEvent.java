// 플레이어가 활이나 쇠뇌에 쓸 화살을 고르는 동안 화살 후보마다 플레이어의 region 스레드에서 불린다(Paper PlayerReadyArrowEvent). 취소하면 그 화살을 건너뛰고 다음 후보를 본다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerReadyArrowEvent extends PlayerEvent implements Cancellable {

    private final ItemStack bow;
    private final ItemStack arrow;
    private boolean cancelled;

    public PlayerReadyArrowEvent(Player player, ItemStack bow, ItemStack arrow) {
        super(player);
        this.bow = bow;
        this.arrow = arrow;
    }

    /** 활이나 쇠뇌. */
    public ItemStack bow() { return bow; }

    /** 쓰려는 화살. */
    public ItemStack arrow() { return arrow; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
