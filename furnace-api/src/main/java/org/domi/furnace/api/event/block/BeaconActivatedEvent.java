// 비콘이 켜질 때(80틱 점검에서 단 수가 0 에서 1 이상이 될 때) 블록의 region 스레드에서 불린다. 취소할 수 없다(Paper 와 같다).
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.world.BlockPos;

public final class BeaconActivatedEvent extends BlockEvent {

    public BeaconActivatedEvent(String world, BlockPos pos) {
        super(world, pos);
    }
}
