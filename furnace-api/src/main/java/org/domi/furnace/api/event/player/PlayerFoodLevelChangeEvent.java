// 플레이어의 허기 수치가 바뀌기 직전(음식 먹기·굶주림)에 플레이어를 가진 region 스레드에서 불린다. 취소하면 수치가 바뀌지 않고, 새 수치는 바꿀 수 있다(Paper FoodLevelChangeEvent).
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerFoodLevelChangeEvent extends PlayerEvent implements Cancellable {

    private final ItemStack item;
    private int foodLevel;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    /** @param item 먹은 음식(굶주림이면 null) */
    public PlayerFoodLevelChangeEvent(Player player, int foodLevel, ItemStack item) {
        super(player);
        this.foodLevel = foodLevel;
        this.item = item;
    }

    /** 바뀐 뒤의 허기 수치(0~20 으로 잘리기 전 값일 수 있다). */
    public int foodLevel() { return foodLevel; }

    public void setFoodLevel(int foodLevel) { this.foodLevel = foodLevel; }

    /** 먹은 음식, 굶주림 등 아이템 없는 변화면 null. */
    public ItemStack item() { return item; }
}
