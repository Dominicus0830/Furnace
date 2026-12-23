// 습격이 승리나 패배로 끝난 직후 습격을 가진 region 스레드에서 불린다. 취소할 수 없다. raid().status() 가 결과다.
package org.domi.furnace.api.event.world;

import java.util.List;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.world.RaidInfo;

public final class RaidFinishEvent extends WorldEvent {

    private final RaidInfo raid;
    private final List<Player> winners;

    public RaidFinishEvent(RaidInfo raid, List<Player> winners) {
        super(raid.dimension());
        this.raid = raid;
        this.winners = List.copyOf(winners);
    }

    /** 이벤트 때의 습격 모습. */
    public RaidInfo raid() { return raid; }

    /** 마을의 영웅 효과를 받은 플레이어들. 졌으면 비어 있다. */
    public List<Player> winners() { return winners; }
}
