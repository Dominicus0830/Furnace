// 피글린이 물물교환으로 받은 금괴의 답례를 던지기 직전에 피글린을 가진 region 스레드에서 불린다. 답례 목록을 바꿀 수 있고, 취소하면 아무것도 던지지 않는다.
package org.domi.furnace.api.event.entity;

import java.util.List;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class PiglinBarterEvent extends EntityEvent implements Cancellable {

    private final ItemStack input;
    private final List<ItemStack> outcome;
    private boolean cancelled;

    public PiglinBarterEvent(Entity entity, ItemStack input, List<ItemStack> outcome) {
        super(entity);
        this.input = input;
        this.outcome = outcome;
    }

    /** 피글린이 받은 물건. */
    public ItemStack input() { return input; }

    /** 던질 답례. 바꿀 수 있는 목록이다. */
    public List<ItemStack> outcome() { return outcome; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
