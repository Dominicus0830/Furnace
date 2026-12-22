// 거북, 개구리, 스니퍼가 짝짓기로 알을 갖기 직전에 어미를 가진 region 스레드에서 불린다. 취소하면 알을 갖지 않고 둘 다 사랑 모드가 풀린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class EntityFertilizeEggEvent extends EntityEvent implements Cancellable {

    private final Entity father;
    private final Player breeder;
    private final ItemStack bredWith;
    private int experience;
    private boolean cancelled;

    public EntityFertilizeEggEvent(Entity entity, Entity father, Player breeder, ItemStack bredWith, int experience) {
        super(entity);
        this.father = father;
        this.breeder = breeder;
        this.bredWith = bredWith;
        this.experience = experience;
    }

    /** 짝. */
    public Entity father() { return father; }

    /** 먹이를 준 플레이어. 없으면 null. */
    public Player breeder() { return breeder; }

    /** 먹인 물건. 모르면 null. */
    public ItemStack bredWith() { return bredWith; }

    /** 떨어뜨릴 경험치. */
    public int experience() { return experience; }

    public void experience(int experience) { this.experience = experience; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
