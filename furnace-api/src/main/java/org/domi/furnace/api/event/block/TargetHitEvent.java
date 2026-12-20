// 투사체가 과녁 블록에 맞아 신호를 정한 뒤 켜기 앞에 그 블록의 region 스레드에서 불린다(Paper TargetHitEvent).
// 취소하면 신호도 발전 과제·통계도 없다. 신호 세기(1~15)를 바꾸면 그 세기로 켜진다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class TargetHitEvent extends BlockEvent implements Cancellable {

    private final Entity projectile;
    private final String face;
    private int signalStrength;
    private boolean cancelled;

    public TargetHitEvent(String world, BlockPos pos, Entity projectile, String face, int signalStrength) {
        super(world, pos);
        this.projectile = projectile;
        this.face = face;
        this.signalStrength = signalStrength;
    }

    public Entity projectile() { return projectile; }

    /** 맞은 면(north·up 등). */
    public String face() { return face; }

    public int signalStrength() { return signalStrength; }

    public void setSignalStrength(int signalStrength) { this.signalStrength = Math.max(0, Math.min(15, signalStrength)); }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
