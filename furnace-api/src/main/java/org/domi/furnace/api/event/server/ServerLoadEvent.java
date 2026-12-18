// 서버 시작 완료("Done") 직후, 모든 플러그인이 켜진 뒤에 한 번 시작 스레드에서 불린다. 전체 다시 읽기(/reload confirm·Server.reload) 끝에도 전역 스레드에서 불린다.
package org.domi.furnace.api.event.server;

import org.domi.furnace.api.event.Event;

public final class ServerLoadEvent extends Event {

    private final boolean reload;

    public ServerLoadEvent() { this(false); }

    public ServerLoadEvent(boolean reload) { this.reload = reload; }

    /** 전체 다시 읽기 끝이면 참(Bukkit LoadType.RELOAD), 서버 시작이면 거짓(STARTUP). */
    public boolean reload() { return reload; }
}
