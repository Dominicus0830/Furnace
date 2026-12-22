// 스컬크 촉매에 새 덩어리(전하)가 생기기 직전에, 촉매의 region 스레드에서 불린다(Paper SculkBloomEvent).
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class SculkBloomEvent extends BlockEvent implements Cancellable {

    private int charge;
    private boolean cancelled;

    /** pos 는 덩어리가 생기는 칸. */
    public SculkBloomEvent(String world, BlockPos pos, int charge) {
        super(world, pos);
        this.charge = charge;
    }

    public int charge() { return charge; }

    public void setCharge(int charge) { this.charge = charge; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
