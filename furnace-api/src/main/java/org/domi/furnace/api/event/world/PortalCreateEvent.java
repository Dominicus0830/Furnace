// 차원문 블록이 만들어지기 직전에 그 칸의 region 스레드에서 불린다. Paper PortalCreateEvent 의 세 원인을 모두 알린다.
//   FIRE: 불로 틀 안을 점화해 지옥문이 만들어질 때. blocks 는 채워질 지옥문 블록(축까지 정해진 값)이다. entity 는 부싯돌·불쏘시개를 쓴 플레이어, 그 밖의 점화(디스펜서·번짐 등)는 null.
//   NETHER_PAIR: 차원 이동 도착 쪽에 지옥문이 없어 새로 만들 때. blocks 는 바뀔 모든 칸(발판·틀·문)이고 entity 는 건너는 엔티티다.
//   END_PLATFORM: 엔드로 들어간 엔티티를 위해 흑요석 발판을 만들 때. blocks 는 바뀔 칸(5×5 흑요석과 위 3층 공기 중 이미 같은 블록인 칸은 뺀다)이고 entity 는 건너는 엔티티다.
//     월드 생성 중 발판(end_platform 지형)은 엔티티가 없어 Paper 처럼 이 이벤트를 부르지 않는다.
// 취소하면 만들지 않는다(FIRE 는 불만 남고, NETHER_PAIR 는 도착 지옥문을 못 만들어 이동이 실패하고, END_PLATFORM 은 발판 없이 도착한다).
package org.domi.furnace.api.event.world;

import java.util.List;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockSnapshot;

public final class PortalCreateEvent extends WorldEvent implements Cancellable {
    public enum Reason { FIRE, NETHER_PAIR, END_PLATFORM }

    private final List<BlockSnapshot> blocks;
    private final Entity entity;
    private final Reason reason;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public PortalCreateEvent(String world, List<BlockSnapshot> blocks, Reason reason) { this(world, blocks, reason, null); }

    public PortalCreateEvent(String world, List<BlockSnapshot> blocks, Reason reason, Entity entity) {
        super(world);
        this.blocks = List.copyOf(blocks);
        this.reason = reason;
        this.entity = entity;
    }

    /** 만들어질 블록(바뀔 순서대로, 새 값). */
    public List<BlockSnapshot> blocks() { return blocks; }

    public Reason reason() { return reason; }

    /** 원인이 된 엔티티(없으면 null). */
    public Entity entity() { return entity; }
}
