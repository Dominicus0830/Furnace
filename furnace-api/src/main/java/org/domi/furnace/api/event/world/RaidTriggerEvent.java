// 습격 징조가 있는 플레이어가 마을에서 습격을 일으키거나 진행 중인 습격의 단계를 올리기 직전에 그 region 스레드에서 불린다.
// 취소하면 습격이 생기거나 커지지 않고, 플레이어의 습격 징조 효과가 사라진다.
package org.domi.furnace.api.event.world;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.RaidInfo;

public final class RaidTriggerEvent extends WorldEvent implements Cancellable {

    private final RaidInfo raid;
    private final Player player;
    private boolean cancelled;

    public RaidTriggerEvent(RaidInfo raid, Player player) {
        super(raid.dimension());
        this.raid = raid;
        this.player = player;
    }

    /** 이벤트 때의 습격 모습. */
    public RaidInfo raid() { return raid; }

    /** 습격을 일으킨 플레이어. */
    public Player player() { return player; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
