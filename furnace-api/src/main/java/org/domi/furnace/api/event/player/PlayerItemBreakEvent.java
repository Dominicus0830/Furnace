// 플레이어의 내구도 아이템이 다 닳아 부서질 때, 칸의 마지막 한 개를 줄이기 직전에 불린다(Paper PlayerItemBreakEvent). 취소할 수 없다.
// 이 뒤 아이템은 하나 줄고 내구도는 0 으로 돌아간다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerItemBreakEvent extends PlayerEvent {

    private final ItemStack item;

    /** @param item 부서진 아이템(내구도가 최대에 이른 모습) */
    public PlayerItemBreakEvent(Player player, ItemStack item) {
        super(player);
        this.item = item;
    }

    public ItemStack item() { return item; }
}
