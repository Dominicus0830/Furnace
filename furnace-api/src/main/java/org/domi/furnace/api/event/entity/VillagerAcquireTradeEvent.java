// 주민이나 떠돌이 상인에게 새 거래가 생기는 순간 그 엔티티의 region 스레드에서 거래마다 한 번 불린다(Paper VillagerAcquireTradeEvent). 거래를 다른 것으로 바꿀 수 있고, 취소하면 그 거래는 생기지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.MerchantRecipe;
import org.domi.furnace.api.event.Cancellable;

public final class VillagerAcquireTradeEvent extends EntityEvent implements Cancellable {

    private MerchantRecipe recipe;
    private boolean cancelled;

    public VillagerAcquireTradeEvent(Entity entity, MerchantRecipe recipe) {
        super(entity);
        this.recipe = recipe;
    }

    /** 새로 생기는 거래. */
    public MerchantRecipe recipe() { return recipe; }

    public void recipe(MerchantRecipe recipe) { this.recipe = recipe; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
