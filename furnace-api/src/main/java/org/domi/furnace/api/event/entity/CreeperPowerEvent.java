// 크리퍼가 충전되거나 풀리기 직전(Paper CreeperPowerEvent)에 그 크리퍼의 region 스레드에서 불린다. 번개를 맞았거나 플러그인이 바꿀 때.
// 취소하면 충전 상태가 그대로다. 구조물 생성 중 크리퍼는 내지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class CreeperPowerEvent extends EntityEvent implements Cancellable {

    private final Entity lightning;
    private final PowerCause cause;
    private boolean cancelled;

    public CreeperPowerEvent(Entity creeper, Entity lightning, PowerCause cause) {
        super(creeper);
        this.lightning = lightning;
        this.cause = cause;
    }

    /** 맞은 번개(까닭이 LIGHTNING 일 때만, 아니면 null). */
    public Entity lightning() { return lightning; }

    public PowerCause cause() { return cause; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    /** 충전 까닭(Bukkit PowerCause 와 같은 이름). */
    public enum PowerCause {
        /** 번개를 맞음. */
        LIGHTNING,
        /** 플러그인이 충전함. */
        SET_ON,
        /** 플러그인이 충전을 풂. */
        SET_OFF
    }
}
