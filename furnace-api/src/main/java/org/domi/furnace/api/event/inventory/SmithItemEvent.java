// 플레이어가 대장장이 작업대 결과 칸을 클릭해 꺼내기 직전에 불린다. InventoryClickEvent 의 하위 이벤트라 그 구독자도 받는다.
// 취소하면 꺼내지 않고 창을 다시 보낸다(재료도 줄지 않는다). 결과 칸이 비어 있으면 부르지 않는다.
package org.domi.furnace.api.event.inventory;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.inventory.InventorySnapshot;
import org.domi.furnace.api.item.ItemStack;

public final class SmithItemEvent extends InventoryClickEvent {

    public SmithItemEvent(Player player, InventorySnapshot inventory, int slot, int button, String clickType, ItemStack cursor) {
        super(player, inventory, slot, button, clickType, cursor);
    }

    /** 꺼낼 결과(결과 칸 내용). */
    public ItemStack result() { return current(); }
}
