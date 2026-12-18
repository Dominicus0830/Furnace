// 데이터 팩을 다시 읽어 새 데이터(태그·레시피·함수·명령 트리)를 다 적용한 뒤 전역 스레드에서 불린다(Paper ServerResourcesReloadedEvent 자리).
package org.domi.furnace.api.event.server;

import java.util.Objects;
import org.domi.furnace.api.event.Event;

public final class DataPacksReloadedEvent extends Event {

    /** 누가 다시 읽게 했는가 — 명령(/reload·/datapack)인지 플러그인(Server.reloadData·데이터 팩 켜고 끄기·전체 다시 읽기)인지. */
    public enum Cause { COMMAND, PLUGIN }

    private final Cause cause;

    public DataPacksReloadedEvent(Cause cause) { this.cause = Objects.requireNonNull(cause, "cause"); }

    public Cause cause() { return cause; }
}
