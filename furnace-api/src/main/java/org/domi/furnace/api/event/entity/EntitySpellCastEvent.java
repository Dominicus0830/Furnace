// 소환사 같은 주문 쓰는 우민이 준비를 끝내고 주문을 쓰기 직전에 그 region 스레드에서 불린다. 취소하면 이번 주문을 쓰지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntitySpellCastEvent extends EntityEvent implements Cancellable {

    private final Spell spell;
    private boolean cancelled;

    public EntitySpellCastEvent(Entity entity, Spell spell) {
        super(entity);
        this.spell = spell;
    }

    /** 쓰려는 주문. */
    public Spell spell() { return spell; }

    /** 주문 종류: 없음, 벡스 소환, 송곳니, 양 색 바꾸기, 투명, 실명. */
    public enum Spell { NONE, SUMMON_VEX, FANGS, WOLOLO, DISAPPEAR, BLINDNESS }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
