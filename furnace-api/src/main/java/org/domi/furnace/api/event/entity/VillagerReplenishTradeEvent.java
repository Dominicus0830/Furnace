// 주민이 직업 블록에서 물건을 다시 채울 때 거래마다 한 번 엔티티의 region 스레드에서 불린다(Paper VillagerReplenishTradeEvent). 취소하면 그 거래의 사용 횟수가 그대로 남는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.MerchantRecipe;
import org.domi.furnace.api.event.Cancellable;

public final class VillagerReplenishTradeEvent extends EntityEvent implements Cancellable {

    private final MerchantRecipe recipe;
    private boolean cancelled;

    public VillagerReplenishTradeEvent(Entity entity, MerchantRecipe recipe) {
        super(entity);
        this.recipe = recipe;
    }

    /** 다시 채울 거래. */
    public MerchantRecipe recipe() { return recipe; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
