// 투척 물약이 깨져 둘레 생물에게 효과를 걸기 직전에 물약을 가진 region 스레드에서 불린다. 생물마다 세기(0~1)를 바꿀 수 있고, 0 으로 두면 그 생물에게는 걸지 않는다.
// 취소하면 아무에게도 걸지 않고 깨지는 입자도 나오지 않는다. 물약은 그래도 사라진다. 물이 든 물약은 WaterBottleSplashEvent 로 불린다.
package org.domi.furnace.api.event.entity;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockSnapshot;

public final class PotionSplashEvent extends EntityEvent implements Cancellable {

    private record Affected(Entity entity, double intensity) {}

    private final Entity hitEntity;
    private final BlockSnapshot hitBlock;
    private final String hitFace;
    private final Map<UUID, Affected> affected = new LinkedHashMap<>();
    private boolean cancelled;

    public PotionSplashEvent(Entity potion, Entity hitEntity, BlockSnapshot hitBlock, String hitFace, Map<Entity, Double> affected) {
        super(potion);
        this.hitEntity = hitEntity;
        this.hitBlock = hitBlock;
        this.hitFace = hitFace;
        affected.forEach((e, d) -> this.affected.put(e.uniqueId(), new Affected(e, d)));
    }

    /** 직접 맞은 엔티티. 블록에 맞았으면 null. */
    public Entity hitEntity() { return hitEntity; }

    /** 맞은 블록. 엔티티에 맞았으면 null. */
    public BlockSnapshot hitBlock() { return hitBlock; }

    /** 맞은 면(down, up, north, south, west, east). 블록에 맞은 것이 아니면 null. */
    public String hitFace() { return hitFace; }

    /** 효과를 받을 생물들(지금 사본). */
    public List<Entity> affectedEntities() { return affected.values().stream().map(Affected::entity).toList(); }

    /** 이 생물이 받을 세기(0~1). 목록에 없으면 0. */
    public double intensity(Entity entity) {
        Affected a = affected.get(entity.uniqueId());
        return a == null ? 0.0 : a.intensity;
    }

    /** 이 생물이 받을 세기를 정한다. 0 이하이면 목록에서 빠지고 1 을 넘으면 1 이 된다. 목록에 없던 생물을 넣을 수도 있다. */
    public void intensity(Entity entity, double intensity) {
        Affected old = affected.get(entity.uniqueId());
        if (intensity <= 0.0) affected.remove(entity.uniqueId());
        else affected.put(entity.uniqueId(), new Affected(old == null ? entity : old.entity, Math.min(intensity, 1.0)));
    }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
