// 월드(차원)가 주체인 이벤트의 바탕.
package org.domi.furnace.api.event.world;

import org.domi.furnace.api.event.Event;

public abstract class WorldEvent extends Event {

    private final String world;

    protected WorldEvent(String world) { this.world = world; }

    /** @param async 서버의 region/전역 스레드가 아닌 곳(청크 생성 스레드 등)에서 불리면 true */
    protected WorldEvent(String world, boolean async) {
        super(async);
        this.world = world;
    }

    /** 차원 키(minecraft:overworld). */
    public String world() { return world; }
}
