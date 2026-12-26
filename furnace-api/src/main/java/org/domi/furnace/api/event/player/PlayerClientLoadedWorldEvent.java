// 접속·부활 뒤 클라이언트가 지형을 다 그렸다고 알리거나(timeout=false) 기다리는 시간이 끝났을 때(timeout=true) 불린다(Paper PlayerClientLoadedWorldEvent).
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;

public final class PlayerClientLoadedWorldEvent extends PlayerEvent {

    private final boolean timeout;

    public PlayerClientLoadedWorldEvent(Player player, boolean timeout) {
        super(player);
        this.timeout = timeout;
    }

    public boolean isTimeout() { return timeout; }
}
