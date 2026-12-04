// 서버가 플레이어의 점프를 알아챘을 때(이동 패킷: 서버가 아는 땅 + 패킷은 공중 + 위로 움직임) 플레이어를 가진 region 스레드에서,
// 점프 속도를 쓰기 전에 불린다. 취소하면 from 으로 되돌린다(보정 텔레포트). Paper PlayerJumpEvent 와 같은 시점·뜻.
// from 은 마지막으로 알린 자리, to 는 패킷이 말한 자리와 시선.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.Location;

public final class PlayerJumpEvent extends PlayerEvent implements Cancellable {

    private final Location from, to;
    private boolean cancelled;

    public PlayerJumpEvent(Player player, Location from, Location to) {
        super(player);
        this.from = from;
        this.to = to;
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public Location from() { return from; }

    public Location to() { return to; }
}
