// 클라이언트의 client_tick_end 를 처리할 때 플레이어의 소유 스레드에서 불린다(Paper ClientTickEndEvent).
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;

public final class PlayerClientTickEndEvent extends PlayerEvent {

    public PlayerClientTickEndEvent(Player player) { super(player); }
}
