// 월드 경계의 중심을 바꾸기 직전(Paper WorldBorderCenterChangeEvent 와 같은 자리). 새 중심을 고치거나 취소할 수 있다(취소하면 중심 그대로).
// 중심 y 는 늘 0 이다. 보더를 바꾸는 스레드(명령·플러그인·서버 틱)에서 불린다.
package org.domi.furnace.api.event.world;

import org.domi.furnace.api.event.Cancellable;

public final class WorldBorderCenterChangeEvent extends WorldEvent implements Cancellable {

    private final double oldX, oldZ;
    private double newX, newZ;
    private boolean cancelled;

    public WorldBorderCenterChangeEvent(String world, double oldX, double oldZ, double newX, double newZ) {
        super(world);
        this.oldX = oldX;
        this.oldZ = oldZ;
        this.newX = newX;
        this.newZ = newZ;
    }

    public double oldX() { return oldX; }

    public double oldZ() { return oldZ; }

    public double newX() { return newX; }

    public double newZ() { return newZ; }

    public void newCenter(double x, double z) {
        this.newX = x;
        this.newZ = z;
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
