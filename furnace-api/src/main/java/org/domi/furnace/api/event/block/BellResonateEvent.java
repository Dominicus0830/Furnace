// 종이 울린 뒤 40틱 만에 근처 습격자(48칸 안)를 빛나게 하기 직전 그 블록의 region 스레드에서 불린다(Bukkit BellResonateEvent). 취소는 없다.
// resonated 에서 빼면 그 습격자는 빛나지 않는다(고칠 수 있는 목록).
package org.domi.furnace.api.event.block;

import java.util.List;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.world.BlockPos;

public final class BellResonateEvent extends BlockEvent {

    private final List<Entity> resonated;

    public BellResonateEvent(String world, BlockPos pos, List<Entity> resonated) {
        super(world, pos);
        this.resonated = resonated;
    }

    public List<Entity> resonated() { return resonated; }
}
