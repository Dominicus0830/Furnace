// 엔티티 자세가 바뀌기 직전에(Paper Entity#setPose 의 EntityPoseChangeEvent) 그 엔티티의 region 스레드에서 불린다. 취소할 수 없다.
// 자세가 고정된 엔티티(fixedPose)나 같은 자세로 바꾸는 호출은 내지 않는다. 플레이어 자세(서버가 매 틱 계산)는 아직 내지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Pose;

public final class EntityPoseChangeEvent extends EntityEvent {

    private final Pose pose;

    public EntityPoseChangeEvent(Entity entity, Pose pose) {
        super(entity);
        this.pose = pose;
    }

    /** 바뀔 자세. */
    public Pose pose() { return pose; }
}
