// 마녀가 손에 든 물약을 다 마시고 효과를 받기 직전(Paper WitchConsumePotionEvent) 그 마녀의 region 스레드에서 불린다. 마시는 물약이 아닌 아이템이면 부르지 않는다.
// 취소하거나 potion 을 null 로 바꾸면 효과를 받지 않고, potion 을 바꾸면 그 물약의 효과를 받는다(물약 아이템이어야 효과가 있다).
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class WitchConsumePotionEvent extends EntityEvent implements Cancellable {

    private ItemStack potion;
    private boolean cancelled;

    public WitchConsumePotionEvent(Entity witch, ItemStack potion) {
        super(witch);
        this.potion = potion;
    }

    /** 마시는 물약. null 이면 취소와 같다. */
    public ItemStack potion() { return potion; }

    public void potion(ItemStack potion) { this.potion = potion; }

    /** 취소했거나 potion 이 null 이면 true(Paper 와 같다). */
    @Override
    public boolean isCancelled() { return cancelled || potion == null; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
