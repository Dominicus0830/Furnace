package org.bukkit.event.entity;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Pose;
import org.bukkit.event.HandlerList;

/** 엔티티 자세가 바뀌기 직전(Paper Entity#setPose 와 같다). 취소할 수 없다. 고정 자세·같은 자세·플레이어 자세 계산은 내지 않는다. */
public class EntityPoseChangeEvent extends EntityEvent {

    private static final HandlerList handlers = new HandlerList();

    private final Pose pose;

    public EntityPoseChangeEvent(Entity who, Pose pose) {
        super(who);
        this.pose = pose;
    }

    /** 바뀔 자세. */
    public Pose getPose() { return pose; }

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }
}
