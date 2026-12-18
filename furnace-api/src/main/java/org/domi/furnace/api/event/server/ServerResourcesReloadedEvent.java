// 데이터 팩(리소스) 다시 읽기가 끝난 뒤 전역 스레드에서 불린다(Paper ServerResourcesReloadedEvent).
package org.domi.furnace.api.event.server;

import java.util.Objects;
import org.domi.furnace.api.event.Event;

public final class ServerResourcesReloadedEvent extends Event {

    public enum Cause { COMMAND, PLUGIN }

    private final Cause cause;

    public ServerResourcesReloadedEvent(Cause cause) { this.cause = Objects.requireNonNull(cause, "cause"); }

    public Cause cause() { return cause; }
}
