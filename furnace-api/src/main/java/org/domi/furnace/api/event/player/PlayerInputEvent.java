// 클라이언트가 보낸 누른 키(player_input)가 바뀔 때. 플레이어를 가진 region 스레드에서 불린다(Paper PlayerInputEvent).
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;

public final class PlayerInputEvent extends PlayerEvent {

    private final int keys;

    public PlayerInputEvent(Player player, int keys) {
        super(player);
        this.keys = keys;
    }

    /** 누른 키 비트: 1 앞, 2 뒤, 4 왼, 8 오른, 16 점프, 32 웅크림, 64 달리기. */
    public int keys() { return keys; }
}
