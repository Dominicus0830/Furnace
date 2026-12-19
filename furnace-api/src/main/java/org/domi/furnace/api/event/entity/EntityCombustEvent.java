// 엔티티가 불붙기 직전에, 그 엔티티(또는 불붙인 쪽)를 가진 region 스레드에서 불린다(Paper EntityCombustEvent·ByBlockEvent·ByEntityEvent).
// 불붙이는 시간(초)을 바꾸거나 취소할 수 있다. 불 블록·용암·번개처럼 "불 틱 +1 뒤 0 이면" 붙는 경우는 취소하면 그 +1 도 되돌린다.
// 구독자가 없으면 객체를 만들지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class EntityCombustEvent extends EntityEvent implements Cancellable {

    private final Entity combuster;
    private final boolean byBlock;
    private final String combusterWorld;
    private final BlockPos combusterBlock;
    private float duration;
    private boolean cancelled;

    /**
     * @param combuster      불붙인 엔티티(좀비, 불붙은 화살, 작은 불덩이, 번개, 화염 마법 부여의 주인), 없으면 null
     * @param byBlock        블록 때문에 붙는다(불, 용암) — 칸을 모르면 combusterBlock 이 null 이어도 블록 쪽이다
     * @param combusterWorld combusterBlock 의 월드
     */
    public EntityCombustEvent(Entity entity, float duration, Entity combuster, boolean byBlock, String combusterWorld, BlockPos combusterBlock) {
        super(entity);
        this.duration = duration;
        this.combuster = combuster;
        this.byBlock = byBlock;
        this.combusterWorld = combusterWorld;
        this.combusterBlock = combusterBlock;
    }

    /** 불붙는 시간(초). */
    public float duration() { return duration; }

    public void setDuration(float seconds) { this.duration = seconds; }

    /** 불붙인 엔티티. 블록이거나 원인이 없으면 null. */
    public Entity combuster() { return combuster; }

    /** 블록 때문에 붙는가(불 블록, 용암). */
    public boolean byBlock() { return byBlock; }

    /** 불붙인 블록의 월드. 없으면 null. */
    public String combusterWorld() { return combusterWorld; }

    /** 불붙인 블록 칸. 블록 쪽인데도 칸을 모르면(용암 칸을 못 찾음) null. */
    public BlockPos combusterBlock() { return combusterBlock; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
