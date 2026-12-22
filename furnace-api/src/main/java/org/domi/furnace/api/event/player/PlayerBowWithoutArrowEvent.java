// 화살이 없는 서바이벌 플레이어가 활을 당기려 할 때 불린다. setAllowed(true) 면 당기기를 시작한다(놓아도 화살은 나가지 않는다 —
// 쏘는 것은 플러그인이 PlayerStopUsingItemEvent 에서 한다).
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.entity.Player;

public final class PlayerBowWithoutArrowEvent extends PlayerEvent {

    private final Hand hand;
    private boolean allowed;

    public PlayerBowWithoutArrowEvent(Player player, Hand hand) {
        super(player);
        this.hand = hand;
    }

    public Hand hand() { return hand; }

    public boolean allowed() { return allowed; }

    public void setAllowed(boolean allowed) { this.allowed = allowed; }
}
