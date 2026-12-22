// 화이트리스트를 켜거나 끄기 직전에 불린다(명령·API 모두). 막을 수는 없다. 바꾸는 스레드(명령이면 전역 스레드)에서 불린다.
package org.domi.furnace.api.event.server;

import org.domi.furnace.api.event.Event;

public final class WhitelistToggleEvent extends Event {

    private final boolean enabled;

    public WhitelistToggleEvent(boolean enabled) { this.enabled = enabled; }

    /** 이제 켜지는가. */
    public boolean isEnabled() { return enabled; }
}
