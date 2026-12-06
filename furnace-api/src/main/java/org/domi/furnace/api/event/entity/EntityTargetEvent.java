// 몹의 공격 대상이 바뀌기 직전(새 대상이 생기거나 대상을 잃을 때)에 몹의 region 스레드에서 불린다. 취소하면 대상을 바꾸지 않는다.
// 같은 대상을 다시 정할 때는 부르지 않는다. 브레인으로 움직이는 몹(피글린, 호글린, 워든 등)의 공격 기억은 아직 해당하지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.LivingEntity;
import org.domi.furnace.api.event.Cancellable;

public final class EntityTargetEvent extends EntityEvent implements Cancellable {

    private Entity target;
    private final TargetReason reason;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public EntityTargetEvent(Entity entity, Entity target) { this(entity, target, TargetReason.UNKNOWN); }

    public EntityTargetEvent(Entity entity, Entity target, TargetReason reason) {
        super(entity);
        this.target = target;
        this.reason = reason;
    }

    /** 새 대상(null = 대상을 잃음). */
    public Entity target() { return target; }

    /**
     * 대상을 바꾼다(Paper EntityTargetLivingEntityEvent#setTarget). 살아 있는 엔티티(플레이어 포함)나 null 만 받고 다른 것은 무시한다.
     * 몹과 같은 월드에 없는 엔티티면 처음 대상 그대로 정한다.
     */
    public void target(Entity target) {
        if (target == null || target instanceof LivingEntity) this.target = target;
    }

    /** 대상을 정한 까닭(Paper EntityTargetEvent.TargetReason 과 같은 이름). */
    public TargetReason reason() { return reason; }

    /** 대상을 정한 까닭. 바닐라 몹 AI 가 정한 것은 Paper 와 같은 값이고, 플러그인이 정한 것은 CUSTOM. */
    public enum TargetReason {
        /** 대상이 죽었다. */
        TARGET_DIED,
        /** 가장 가까운 플레이어를 골랐다. */
        CLOSEST_PLAYER,
        /** 자기를 때린 것을 노린다. */
        TARGET_ATTACKED_ENTITY,
        /** 좀비 피글린(옛 이름) — 서버는 쓰지 않는다(Bukkit 과 이름을 맞추려고 둔다). */
        @Deprecated
        PIG_ZOMBIE_TARGET,
        /** 대상을 잊었다(놓쳤다). */
        FORGOT_TARGET,
        /** 주인을 때린 것을 노린다. */
        TARGET_ATTACKED_OWNER,
        /** 주인이 때린 것을 노린다. */
        OWNER_ATTACKED_TARGET,
        /** 아무 까닭 없이 고른 대상. */
        RANDOM_TARGET,
        /** 마을을 지키는 철 골렘. */
        DEFEND_VILLAGE,
        /** 가까운 동료를 때린 것을 노린다. */
        TARGET_ATTACKED_NEARBY_ENTITY,
        /** 좀비 지원군이 대상을 이어받았다. */
        REINFORCEMENT_TARGET,
        /** 부딪혀서 노린다. */
        COLLISION,
        /** 플러그인이 정했다. */
        CUSTOM,
        /** 가장 가까운 엔티티를 골랐다. */
        CLOSEST_ENTITY,
        /** 우두머리를 따른다. */
        FOLLOW_LEADER,
        /** 먹이로 꾀었다. */
        TEMPT,
        /** 다른 월드로 간 대상. */
        TARGET_OTHER_LEVEL,
        /** 대상이 더는 알맞지 않다. */
        TARGET_INVALID,
        /** 알 수 없음. */
        UNKNOWN
    }
}
