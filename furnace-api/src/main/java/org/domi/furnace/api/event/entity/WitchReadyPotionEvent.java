// 마녀가 물약을 손에 쥐고 마시기 시작하기 직전에 마녀를 가진 region 스레드에서 불린다. 물약을 바꿀 수 있고, 취소하면 빈손이 된다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class WitchReadyPotionEvent extends EntityEvent implements Cancellable {

    private ItemStack potion;
    private boolean cancelled;

    public WitchReadyPotionEvent(Entity entity, ItemStack potion) {
        super(entity);
        this.potion = potion;
    }

    /** 마실 물약. null 이나 빈 아이템이면 마시지 않는다. */
    public ItemStack potion() { return potion; }

    public void potion(ItemStack potion) { this.potion = potion; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
