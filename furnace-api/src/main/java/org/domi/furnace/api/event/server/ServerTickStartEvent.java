// 서버(전역) 틱이 시작될 때 전역 스레드에서 불린다(Paper ServerTickStartEvent). 구독자가 없으면 객체를 만들지 않는다.
package org.domi.furnace.api.event.server;

import org.domi.furnace.api.event.Event;

public final class ServerTickStartEvent extends Event {

    private final int tickNumber;

    public ServerTickStartEvent(int tickNumber) { this.tickNumber = tickNumber; }

    /** 서버 틱 번호(서버가 시작한 뒤 센 전역 틱). */
    public int tickNumber() { return tickNumber; }
}
