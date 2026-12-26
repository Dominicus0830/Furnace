// 살아 있는 것이 활이나 쇠뇌로 쏠 때, 발사체를 만든 뒤 월드에 넣기 전에 쏜 쪽의 region 스레드에서 불린다(Paper EntityShootBowEvent).
// force 는 Paper 1.20.1 처럼 활은 당긴 힘(0~1), 쇠뇌는 그 발의 쏘는 소리 높이다. 쇠뇌의 다중 발사는 발마다 불리고, 취소하면 그 발만 나가지 않는다(장전은 비워진다).
// 플레이어의 활은 쏜 뒤에 화살을 소비한다 — consumeItem 을 끄면 화살이 줄지 않고 박힌 화살은 창조 모드만 줍는다. 활을 취소하면 화살이 그대로 남는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class EntityShootBowEvent extends EntityEvent implements Cancellable {

    private final ItemStack bow;
    private final ItemStack consumable;
    private final Entity projectile;
    private final boolean mainHand;
    private final float force;
    private boolean consumeItem;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public EntityShootBowEvent(Entity shooter, ItemStack bow, ItemStack consumable, Entity projectile, boolean mainHand, float force, boolean consumeItem) {
        super(shooter);
        this.bow = bow;
        this.consumable = consumable;
        this.projectile = projectile;
        this.mainHand = mainHand;
        this.force = force;
        this.consumeItem = consumeItem;
    }

    public ItemStack bow() { return bow; }

    /** 소비할 탄약(화살). */
    public ItemStack consumable() { return consumable; }

    public Entity projectile() { return projectile; }

    public boolean isMainHand() { return mainHand; }

    public float force() { return force; }

    /** 화살을 소비하는가(플레이어의 활에만 뜻이 있다). */
    public boolean consumeItem() { return consumeItem; }

    public void setConsumeItem(boolean consumeItem) { this.consumeItem = consumeItem; }
}
