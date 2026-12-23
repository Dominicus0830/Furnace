// 살아 있는 것이 활이나 쇠뇌로 쏠 때, 발사체를 만든 뒤 월드에 넣기 전에 쏜 쪽의 region 스레드에서 불린다(Paper EntityShootBowEvent).
// force 는 Paper 처럼 발사 속도(활은 힘 × 3, 쇠뇌 화살은 3.15, 폭죽은 1.6)다. 쇠뇌의 다중 발사는 발마다 불리고, 하나를 취소하면 남은 발도 나가지 않는다(장전은 이미 비었다). 취소하면 발사체를 없애고 쏜 화살은 이미 소비된 채 남는다(Paper 와 같다).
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
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public EntityShootBowEvent(Entity shooter, ItemStack bow, ItemStack consumable, Entity projectile, boolean mainHand, float force) {
        super(shooter);
        this.bow = bow;
        this.consumable = consumable;
        this.projectile = projectile;
        this.mainHand = mainHand;
        this.force = force;
    }

    public ItemStack bow() { return bow; }

    /** 소비된 탄약(화살). */
    public ItemStack consumable() { return consumable; }

    public Entity projectile() { return projectile; }

    public boolean isMainHand() { return mainHand; }

    public float force() { return force; }
}
