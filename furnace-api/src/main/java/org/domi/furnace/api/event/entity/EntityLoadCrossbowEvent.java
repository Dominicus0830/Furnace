// EntityLoadCrossbowEvent — 엔티티(플레이어 포함)가 쇠뇌를 다 당겨 장전하기 직전. 취소하면 장전하지 않는다. 그 엔티티의 region 스레드에서 불린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class EntityLoadCrossbowEvent extends EntityEvent implements Cancellable {

    private final ItemStack crossbow;
    private final Hand hand;
    private boolean consumeItem;
    private boolean cancelled;

    public EntityLoadCrossbowEvent(Entity entity, ItemStack crossbow, Hand hand, boolean consumeItem) {
        super(entity);
        this.crossbow = crossbow;
        this.hand = hand;
        this.consumeItem = consumeItem;
    }

    /** 장전할 쇠뇌. */
    public ItemStack crossbow() { return crossbow; }

    /** 쇠뇌를 든 손. */
    public Hand hand() { return hand; }

    /** 화살을 쓰는가. 끄면 화살을 쓰지 않고 장전하고, 장전 끝 소리도 나지 않는다. */
    public boolean consumeItem() { return consumeItem; }

    public void consumeItem(boolean consumeItem) { this.consumeItem = consumeItem; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
