// 엔더 드래곤이 단계를 바꾸기 직전(Paper EnderDragonChangePhaseEvent)에 그 드래곤의 region 스레드에서 불린다. 이미 그 단계면 내지 않는다.
// 이전 단계는 이미 끝났다(바닐라: end() 뒤에 이벤트). 취소하면 단계는 그대로(새 단계는 시작하지 않는다). newPhase 를 바꾸면 그 단계로 바꾼다.
// 단계 번호는 바닐라 EnderDragonPhase id(0=HOLDING_PATTERN … 10=HOVERING)이고 Bukkit EnderDragon.Phase 순서와 같다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EnderDragonChangePhaseEvent extends EntityEvent implements Cancellable {

    private final int currentPhase;
    private int newPhase;
    private boolean cancelled;

    public EnderDragonChangePhaseEvent(Entity dragon, int currentPhase, int newPhase) {
        super(dragon);
        this.currentPhase = currentPhase;
        this.newPhase = newPhase;
    }

    /** 지금 단계 번호. */
    public int currentPhase() { return currentPhase; }

    /** 바뀔 단계 번호. */
    public int newPhase() { return newPhase; }

    public void newPhase(int newPhase) { this.newPhase = newPhase; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
