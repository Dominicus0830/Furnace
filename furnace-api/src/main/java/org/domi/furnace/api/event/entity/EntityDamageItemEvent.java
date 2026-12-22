// 플레이어가 아닌 살아 있는 개체가 든·입은 내구도 있는 아이템이 깎이기 직전에 불린다(Paper EntityDamageItemEvent).
// damage 는 내구성(unbreaking) 확률로 줄인 뒤의 피해량이다. 바꿀 수 있고(0 이하면 안 깎인다) 취소하면 안 깎인다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class EntityDamageItemEvent extends EntityEvent implements Cancellable {

    private final ItemStack item;
    private int damage;
    private final ItemDamageCause cause;
    private final Entity other;
    private boolean cancelled;

    public EntityDamageItemEvent(Entity entity, ItemStack item, int damage) {
        this(entity, item, damage, ItemDamageCause.ITEM_USE, null);
    }

    public EntityDamageItemEvent(Entity entity, ItemStack item, int damage, ItemDamageCause cause, Entity other) {
        super(entity);
        this.cause = cause;
        this.other = other;
        this.item = item;
        this.damage = damage;
    }

    /** 깎이는 아이템(깎이기 전 모습). */
    public ItemStack item() { return item; }

    public int damage() { return damage; }

    /** 깎인 까닭. */
    public ItemDamageCause cause() { return cause; }

    /** 상대 개체(때린 대상이나 때려 온 쪽). 없거나 모르면 null. */
    public Entity other() { return other; }

    public void setDamage(int damage) { this.damage = damage; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
