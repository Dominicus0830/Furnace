// 플레이어가 든·입은 내구도 있는 아이템이 깎이기 직전에 불린다(Paper PlayerItemDamageEvent). 내구성(unbreaking) 확률로 줄인 뒤의 피해량이 damage 이고,
// 줄이기 전 피해량은 originalDamage 다. 피해량을 바꿀 수 있고(0 이하면 안 깎인다) 취소하면 안 깎인다. 크리에이티브 플레이어에게는 불리지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerItemDamageEvent extends PlayerEvent implements Cancellable {

    private final ItemStack item;
    private final int originalDamage;
    private int damage;
    private boolean cancelled;

    /** @param item 깎이는 아이템(깎이기 전 모습)  @param damage 내구성으로 줄인 뒤 피해량  @param originalDamage 줄이기 전 피해량 */
    public PlayerItemDamageEvent(Player player, ItemStack item, int damage, int originalDamage) {
        super(player);
        this.item = item;
        this.damage = damage;
        this.originalDamage = originalDamage;
    }

    public ItemStack item() { return item; }

    public int damage() { return damage; }

    public void setDamage(int damage) { this.damage = damage; }

    public int originalDamage() { return originalDamage; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
