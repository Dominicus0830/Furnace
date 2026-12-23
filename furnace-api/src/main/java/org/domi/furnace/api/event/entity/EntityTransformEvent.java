// 몹이 다른 몹으로 바뀌기 직전(좀비 → 드라운드, 주민 → 좀비 주민, 돼지 → 좀비 피글린, 해골 → 스트레이, 올챙이 → 개구리, 털 깎은 무시룸 → 소 등)에 그 몹의 region 스레드에서 불린다(Paper EntityTransformEvent).
// entity() 는 없어질 쪽, transformedEntity() 는 아직 월드에 없는 새 몹이다. 취소하면 바뀌지 않고 옛 몹이 그대로 남는다(Paper 처럼 장비는 이미 새 몹으로 옮겨진 뒤다).
package org.domi.furnace.api.event.entity;

import java.util.List;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityTransformEvent extends EntityEvent implements Cancellable {

    public enum Reason { CURED, FROZEN, INFECTION, DROWNED, SHEARED, LIGHTNING, SPLIT, PIGLIN_ZOMBIFIED, METAMORPHOSIS, UNKNOWN }

    private final List<Entity> transformed;
    private final Reason reason;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public EntityTransformEvent(Entity entity, Entity transformed, Reason reason) {
        this(entity, List.of(transformed), reason);
    }

    public EntityTransformEvent(Entity entity, List<Entity> transformed, Reason reason) {
        super(entity);
        this.transformed = List.copyOf(transformed);
        this.reason = reason;
    }

    /** 새 몹(여럿이면 첫째). */
    public Entity transformedEntity() { return transformed.getFirst(); }

    /** 새 몹 모두. 슬라임이 갈라질 때(SPLIT)만 여럿이다. */
    public List<Entity> transformedEntities() { return transformed; }

    public Reason reason() { return reason; }
}
