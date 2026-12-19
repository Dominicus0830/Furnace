// 플레이어가 엔드 관문으로 건널 때(Paper PlayerTeleportEndGatewayEvent) 도착 위치가 정해진 뒤, 그 플레이어를 가진 region 스레드에서 불린다.
// 취소하거나 to 를 null 로 두면 옮기지 않고, to 를 바꾸면 그 좌표·방향으로 간다(월드는 지금 월드 그대로다). 건너기 전 위치가 from, 관문 칸이 gateway.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.Location;

public final class PlayerTeleportEndGatewayEvent extends PlayerEvent implements Cancellable {

    private final Location from;
    private Location to;
    private final BlockPos gateway;
    private boolean cancelled;

    public PlayerTeleportEndGatewayEvent(Player player, Location from, Location to, BlockPos gateway) {
        super(player);
        this.from = from;
        this.to = to;
        this.gateway = gateway;
    }

    public Location from() { return from; }

    /** 도착 위치. null 이면 옮기지 않는다(Paper 와 같다). */
    public Location to() { return to; }

    public void to(Location to) { this.to = to; }

    /** 건너는 관문 칸(from 과 같은 월드). */
    public BlockPos gateway() { return gateway; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
