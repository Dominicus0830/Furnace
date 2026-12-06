package org.bukkit.event.entity;

import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

/**
 * 몹이 대상을 정하거나 잃을 때(Paper 1.21.1 과 같은 이름·서명). Furnace 는 아직 서버 대상 바뀜을 이 이벤트로 잇지 않는다 —
 * 플러그인이 직접 만들어 부르거나(callEvent) 처리기를 등록하는 것은 된다.
 */
public class EntityTargetEvent extends EntityEvent implements Cancellable {

    private static final HandlerList handlers = new HandlerList();

    private boolean cancel = false;
    private Entity target;
    private final TargetReason reason;

    public EntityTargetEvent(Entity entity, Entity target, TargetReason reason) {
        super(entity);
        this.target = target;
        this.reason = reason;
    }

    @Override
    public boolean isCancelled() { return cancel; }

    @Override
    public void setCancelled(boolean cancel) { this.cancel = cancel; }

    public TargetReason getReason() { return reason; }

    public Entity getTarget() { return target; }

    public void setTarget(Entity target) { this.target = target; }

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }

    /** 대상을 정한 까닭(Paper 와 같은 순서). */
    public enum TargetReason {
        TARGET_DIED,
        CLOSEST_PLAYER,
        TARGET_ATTACKED_ENTITY,
        @Deprecated
        PIG_ZOMBIE_TARGET,
        FORGOT_TARGET,
        TARGET_ATTACKED_OWNER,
        OWNER_ATTACKED_TARGET,
        RANDOM_TARGET,
        DEFEND_VILLAGE,
        TARGET_ATTACKED_NEARBY_ENTITY,
        REINFORCEMENT_TARGET,
        COLLISION,
        CUSTOM,
        CLOSEST_ENTITY,
        FOLLOW_LEADER,
        TEMPT,
        TARGET_OTHER_LEVEL,
        TARGET_INVALID,
        UNKNOWN
    }
}
