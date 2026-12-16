// 거래 창에서 플레이어가 왼쪽 목록의 다른 거래를 눌렀을 때(Bukkit TradeSelectEvent). 서버가 재료를 지불 칸으로 옮기기 전에 불린다.
// index 가 새로 고른 거래 번호이고, 창(inventory)의 selectedIndex 는 아직 이전 번호다. 취소하면 고르지 않고 창을 다시 맞춘다.
package org.domi.furnace.api.event.inventory;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.inventory.InventorySnapshot;

public final class TradeSelectEvent extends InventoryEvent implements Cancellable {

    private final int index;
    private boolean cancelled;

    public TradeSelectEvent(Player player, InventorySnapshot inventory, int index) {
        super(player, inventory);
        this.index = index;
    }

    /** 새로 고른 거래 번호. */
    public int index() { return index; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
