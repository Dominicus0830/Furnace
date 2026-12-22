// WitchThrowPotionEvent — 마녀가 던질 물약을 고른 뒤, 던지기 직전. 물약을 바꾸거나 취소할 수 있다. 마녀의 region 스레드에서 불린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class WitchThrowPotionEvent extends EntityEvent implements Cancellable {

    private final Entity target;
    private ItemStack potion;
    private boolean cancelled;

    public WitchThrowPotionEvent(Entity entity, Entity target, ItemStack potion) {
        super(entity);
        this.target = target;
        this.potion = potion;
    }

    /** 노리는 상대. */
    public Entity target() { return target; }

    /** 던질 물약. */
    public ItemStack potion() { return potion; }

    public void potion(ItemStack potion) { this.potion = potion; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
