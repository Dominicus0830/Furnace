// 크리에이티브 클라이언트가 인벤토리 칸에 아이템을 놓거나(1..45) 창 밖으로 버리기(-1) 직전에 불린다. InventoryClickEvent 의 하위 이벤트라 그 구독자도 받는다.
// 취소하면 놓지 않고 창을 다시 보낸다. setItem 으로 놓을 아이템을 바꿀 수 있다.
package org.domi.furnace.api.event.inventory;

import java.util.Objects;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.inventory.InventorySnapshot;
import org.domi.furnace.api.item.ItemStack;

public final class InventoryCreativeEvent extends InventoryClickEvent {

    private ItemStack item;
    private boolean allowed;

    public InventoryCreativeEvent(Player player, InventorySnapshot inventory, int slot, ItemStack item) {
        super(player, inventory, slot, 0, "creative", item);
        this.item = item;
    }

    /** 놓거나 버릴 아이템. */
    public ItemStack item() { return item; }

    public void setItem(ItemStack item) { this.item = Objects.requireNonNull(item, "item"); }

    /** 서버의 개수 검사를 통과하지 못할 아이템도 그대로 놓게 한다. */
    public void allow() { this.allowed = true; }

    public boolean allowed() { return allowed; }
}
