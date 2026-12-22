// 스니퍼의 행동 상태가 바뀐 직후 그 개체의 region 스레드에서 불린다. 알림용이라 취소할 수 없다. entity() 가 스니퍼다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;

public final class SnifferStateChangeEvent extends EntityEvent {

    /** 바닐라 sniffer_state. */
    public enum State { IDLING, FEELING_HAPPY, SCENTING, SNIFFING, SEARCHING, DIGGING, RISING }

    private final State oldState, newState;

    public SnifferStateChangeEvent(Entity sniffer, State oldState, State newState) {
        super(sniffer);
        this.oldState = oldState;
        this.newState = newState;
    }

    public State oldState() { return oldState; }

    public State newState() { return newState; }
}
