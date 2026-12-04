package org.bukkit.event.entity;

import org.bukkit.entity.Entity;
import org.bukkit.event.HandlerList;

/**
 * 엔티티가 월드에서 빠질 때(Paper 1.21.1 과 같다). 플레이어는 내지 않고, 원인이 없는 지우기도 내지 않는다. 취소할 수 없다.
 */
public class EntityRemoveEvent extends EntityEvent {

    private static final HandlerList handlers = new HandlerList();

    private final Cause cause;

    public EntityRemoveEvent(Entity what, Cause cause) {
        super(what);
        this.cause = cause;
    }

    public Cause getCause() { return cause; }

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }

    /** 빠지는 원인. */
    public enum Cause {
        DEATH,
        DESPAWN,
        DROP,
        ENTER_BLOCK,
        EXPLODE,
        HIT,
        MERGE,
        OUT_OF_WORLD,
        PICKUP,
        PLAYER_QUIT,
        PLUGIN,
        TRANSFORMATION,
        UNLOAD,
        DISCARD
    }
}
