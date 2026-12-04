// 서버가 플레이어에게 속도 패킷(set_entity_motion)을 보내기 직전, 플레이어를 가진 region 스레드에서 불린다
// (밀치기·폭발 등으로 hurtMarked 가 선 틱 머리, 근접 공격 뒤 즉시 보내기). 취소하면 보내지 않고 다음 틱에 다시 시도한다.
// 처리기가 속도를 바꾸면 그 속도가 서버 속도가 되어 나간다. Paper(Bukkit) PlayerVelocityEvent 와 같은 시점·뜻.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerVelocityEvent extends PlayerEvent implements Cancellable {

    private double vx, vy, vz;
    private boolean cancelled;

    public PlayerVelocityEvent(Player player, double vx, double vy, double vz) {
        super(player);
        this.vx = vx;
        this.vy = vy;
        this.vz = vz;
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public double vx() { return vx; }

    public double vy() { return vy; }

    public double vz() { return vz; }

    /** 보낼(서버 속도로 넣을) 속도를 바꾼다. */
    public void setVelocity(double x, double y, double z) {
        this.vx = x;
        this.vy = y;
        this.vz = z;
    }
}
