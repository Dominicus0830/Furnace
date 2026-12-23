// 두 동물이나 주민이 번식해 새끼를 낳기 직전에 부모의 region 스레드에서 불린다. entity() 는 아직 월드에 없는 새끼다.
// 취소하면 새끼를 낳지 않고 부모의 사랑 상태도 그대로 둔다(다음 틱에 다시 시도할 수 있다).
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.LivingEntity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class EntityBreedEvent extends EntityEvent implements Cancellable {

    private final LivingEntity mother;
    private final LivingEntity father;
    private final Player breeder;
    private final ItemStack bredWith;
    private int experience;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public EntityBreedEvent(Entity child, LivingEntity mother, LivingEntity father, Player breeder) {
        this(child, mother, father, breeder, null, 0);
    }

    public EntityBreedEvent(Entity child, LivingEntity mother, LivingEntity father, Player breeder, ItemStack bredWith, int experience) {
        super(child);
        this.mother = mother;
        this.father = father;
        this.breeder = breeder;
        this.bredWith = bredWith;
        this.experience = experience;
    }

    public LivingEntity mother() { return mother; }

    public LivingEntity father() { return father; }

    /** 먹이를 준 플레이어(없거나 접속 중이 아니면 null). */
    public Player breeder() { return breeder; }

    /** 사랑 모드로 만든 먹이(없으면 null). */
    public ItemStack bredWith() { return bredWith; }

    /** 번식으로 떨어질 경험치 구슬 양(바닐라는 1~7 을 뽑는다). 바꾸면 그 값이 쓰인다. */
    public int experience() { return experience; }

    public void setExperience(int experience) { this.experience = Math.max(0, experience); }
}
