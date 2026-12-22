// 습격의 파도 하나가 다 나온 직후 습격을 가진 region 스레드에서 불린다. 취소할 수 없다.
package org.domi.furnace.api.event.world;

import java.util.List;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.world.RaidInfo;

public final class RaidSpawnWaveEvent extends WorldEvent {

    private final RaidInfo raid;
    private final Entity leader;
    private final List<Entity> raiders;

    public RaidSpawnWaveEvent(RaidInfo raid, Entity leader, List<Entity> raiders) {
        super(raid.dimension());
        this.raid = raid;
        this.leader = leader;
        this.raiders = List.copyOf(raiders);
    }

    /** 이벤트 때의 습격 모습. */
    public RaidInfo raid() { return raid; }

    /** 이번 파도의 대장. 없으면 null. */
    public Entity leader() { return leader; }

    /** 이번 파도에 나온 습격자들. */
    public List<Entity> raiders() { return raiders; }
}
