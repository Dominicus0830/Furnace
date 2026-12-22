// 깔때기가 아이템을 실제로 옮긴 뒤 블록의 region 스레드에서 불린다(옮기기 전은 InventoryMoveItemEvent). 알림용이라 취소할 수 없다.
package org.domi.furnace.api.event.inventory;

import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.Location;

public final class InventoryItemMovedEvent extends Event {

    private final Location source, destination;
    private final ItemStack item;

    public InventoryItemMovedEvent(Location source, Location destination, ItemStack item) {
        this.source = source;
        this.destination = destination;
        this.item = item;
    }

    /** 꺼낸 용기의 위치. */
    public Location source() { return source; }

    public Location destination() { return destination; }

    /** 옮겨진 아이템. */
    public ItemStack item() { return item; }
}
