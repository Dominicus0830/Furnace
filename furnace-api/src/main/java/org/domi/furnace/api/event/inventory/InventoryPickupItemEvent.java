// 깔때기(블록, 광산 수레)가 땅의 아이템 엔티티를 빨아들이기 직전에 깔때기의 region 스레드에서 불린다(Paper InventoryPickupItemEvent).
// 취소하면 빨아들이지 않는다(그 틱에는 다음 아이템을 본다). inventory 는 이벤트 시점 스냅샷이다.
package org.domi.furnace.api.event.inventory;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.inventory.InventorySnapshot;
import org.domi.furnace.api.world.Location;

public final class InventoryPickupItemEvent extends Event implements Cancellable {

    private final InventorySnapshot inventory;
    private final Location location;
    private final Entity item;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public InventoryPickupItemEvent(InventorySnapshot inventory, Location location, Entity item) {
        this.inventory = inventory;
        this.location = location;
        this.item = item;
    }

    public InventorySnapshot inventory() { return inventory; }

    /** 깔때기를 찾은 자리(블록이면 칸 가운데). */
    public Location location() { return location; }

    /** 빨아들일 아이템 엔티티. */
    public Entity item() { return item; }
}
