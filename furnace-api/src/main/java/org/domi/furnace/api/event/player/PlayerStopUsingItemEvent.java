// 플레이어가 오래 쓰던 아이템(활·먹기·방패 등)의 사용을 놓는 순간, 놓기 처리(활 발사 등) 전에 불린다(Paper PlayerStopUsingItemEvent). 취소할 수 없다.
// ticksHeldFor 는 쓰기 시작해서 놓을 때까지 지난 틱이다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerStopUsingItemEvent extends PlayerEvent {

    private final ItemStack item;
    private final int ticksHeldFor;

    public PlayerStopUsingItemEvent(Player player, ItemStack item, int ticksHeldFor) {
        super(player);
        this.item = item;
        this.ticksHeldFor = ticksHeldFor;
    }

    public ItemStack item() { return item; }

    public int ticksHeldFor() { return ticksHeldFor; }
}
