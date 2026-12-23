// 물이 든 투척 물약이 깨져 둘레 생물을 적시기 직전에 물약을 가진 region 스레드에서 불린다. 다칠 생물(물에 약한 몹), 불이 꺼질 생물, 물기를 채울 아홀로틀을 바꿀 수 있다.
// 취소하면 아무도 적시지 않고 깨지는 입자도 나오지 않는다. 물약은 그래도 사라지고 둘레 블록의 불은 이미 꺼진 뒤다.
package org.domi.furnace.api.event.entity;

import java.util.List;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockSnapshot;

public final class WaterBottleSplashEvent extends EntityEvent implements Cancellable {

    private final Entity hitEntity;
    private final BlockSnapshot hitBlock;
    private final String hitFace;
    private final List<Entity> toDamage;
    private final List<Entity> toRehydrate;
    private final List<Entity> toExtinguish;
    private boolean cancelled;

    /** 세 목록은 바꿀 수 있는 목록이어야 한다. */
    public WaterBottleSplashEvent(Entity potion, Entity hitEntity, BlockSnapshot hitBlock, String hitFace, List<Entity> toDamage, List<Entity> toRehydrate, List<Entity> toExtinguish) {
        super(potion);
        this.hitEntity = hitEntity;
        this.hitBlock = hitBlock;
        this.hitFace = hitFace;
        this.toDamage = toDamage;
        this.toRehydrate = toRehydrate;
        this.toExtinguish = toExtinguish;
    }

    /** 직접 맞은 엔티티. 블록에 맞았으면 null. */
    public Entity hitEntity() { return hitEntity; }

    /** 맞은 블록. 엔티티에 맞았으면 null. */
    public BlockSnapshot hitBlock() { return hitBlock; }

    /** 맞은 면(down, up, north, south, west, east). 블록에 맞은 것이 아니면 null. */
    public String hitFace() { return hitFace; }

    /** 물에 닿아 다칠 생물들. 바꿀 수 있는 목록이다. */
    public List<Entity> toDamage() { return toDamage; }

    /** 물기를 채울 생물들(아홀로틀만 뜻이 있다). 바꿀 수 있는 목록이다. */
    public List<Entity> toRehydrate() { return toRehydrate; }

    /** 붙은 불이 꺼질 생물들. 바꿀 수 있는 목록이다. */
    public List<Entity> toExtinguish() { return toExtinguish; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
