// 바닐라 EntityTracker: 엔티티를 따라간다(눈높이 옵션). 그 몹이 보이는 목록에 있어야 "보인다".
package org.domi.furnace.server.entity.ai.brain;

import java.util.Optional;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.server.entity.Targetable;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.ai.behavior.EntityTracker")
public final class EntityTracker implements PositionTracker {
    private final Targetable entity;
    private final boolean trackEyeHeight;

    private final boolean targetEyeHeight;

    public EntityTracker(Targetable entity, boolean trackEyeHeight) { this(entity, trackEyeHeight, false); }

    /** targetEyeHeight: 블록 위치도 눈높이로(FollowTemptation 의 눈 맞춤 걷기). */
    public EntityTracker(Targetable entity, boolean trackEyeHeight, boolean targetEyeHeight) {
        this.entity = entity;
        this.trackEyeHeight = trackEyeHeight;
        this.targetEyeHeight = targetEyeHeight;
    }

    public Targetable getEntity() { return entity; }

    /** 눈높이를 따라가는가(호환 두뇌 다리가 NMS EntityTracker 를 같게 만든다). */
    public boolean tracksEyeHeight() { return trackEyeHeight; }

    @Override
    public double[] currentPosition() { return new double[] {entity.x(), trackEyeHeight ? entity.eyeY() : entity.y(), entity.z()}; }

    @Override
    public Pos currentBlockPosition() {
        return targetEyeHeight ? new Pos((int) Math.floor(entity.x()), (int) Math.floor(entity.eyeY()), (int) Math.floor(entity.z())) : entity.blockPosition();
    }

    @Override
    public boolean isVisibleBy(Mob looker) {
        if (!entity.isAlive()) return false;
        Optional<NearestVisibleLivingEntities> v = looker.getBrain().getMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES);
        return v.isPresent() && v.get().contains(entity);
    }

    @Override public String toString() { return "EntityTracker for " + entity; }
}
