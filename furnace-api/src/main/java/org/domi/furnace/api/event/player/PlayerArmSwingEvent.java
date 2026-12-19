// 클라이언트가 팔을 휘두르는 패킷(swing)을 보냈을 때(Paper PlayerArmSwingEvent). 플레이어를 소유한 region 스레드에서, 왼쪽 클릭 알림(LEFT_CLICK_AIR) 뒤에 불린다.
// 취소하면 휘두르는 동작을 보는 사람에게 보내지 않는다(Paper 와 같다).
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerArmSwingEvent extends PlayerEvent implements Cancellable {

    private final Hand hand;
    private boolean cancelled;

    public PlayerArmSwingEvent(Player player, Hand hand) {
        super(player);
        this.hand = hand;
    }

    public Hand hand() { return hand; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
