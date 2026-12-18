// 플레이어가 침대에서 100틱을 채워 깊이 잠들 때(밤을 넘기는 데 세어지게 될 때) 플레이어를 가진 region 스레드에서 불린다(Paper PlayerDeepSleepEvent).
// 취소하면 이번 잠 동안은 깊이 잠들지 않는다(잠 카운터가 아주 작은 값이 되어 일어났다 다시 잘 때까지 100 에 닿지 않는다). 구독자가 없으면 객체를 만들지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerDeepSleepEvent extends PlayerEvent implements Cancellable {

    private boolean cancelled;

    public PlayerDeepSleepEvent(Player player) {
        super(player);
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
