// 탈것(보트, 광산 수레, 말, 돼지, 스트라이더)이 옆으로 움직이다 블록에 부딪힌 순간 탈것의 region 스레드에서 불린다(Paper VehicleBlockCollisionEvent). 취소할 수 없다.
// 듣는 플러그인이 없으면 서버는 이 이벤트를 만들지 않는다.
package org.domi.furnace.api.event.vehicle;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.math.Vector3d;
import org.domi.furnace.api.world.BlockPos;

public final class VehicleBlockCollisionEvent extends VehicleEvent {

    private final BlockPos block;
    private final Vector3d velocity;

    public VehicleBlockCollisionEvent(Entity vehicle, BlockPos block, Vector3d velocity) {
        super(vehicle);
        this.block = block;
        this.velocity = velocity;
    }

    /** 부딪힌 블록의 자리. */
    public BlockPos block() { return block; }

    /** 부딪히기 전에 움직이려던 양. */
    public Vector3d velocity() { return velocity; }
}
