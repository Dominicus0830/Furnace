// 지속 물약이 깨져 효과 구름을 월드에 넣기 직전에 물약을 가진 region 스레드에서 불린다. 취소하면 구름이 생기지 않고 깨지는 입자도 나오지 않는다. 물약은 그래도 사라진다.
// 효과가 없는 물약은 allowsEmptyCreation 을 켜야 구름이 생긴다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockSnapshot;

public final class LingeringPotionSplashEvent extends EntityEvent implements Cancellable {

    private final Entity hitEntity;
    private final BlockSnapshot hitBlock;
    private final String hitFace;
    private final Entity cloud;
    private boolean allowsEmptyCreation;
    private boolean cancelled;

    public LingeringPotionSplashEvent(Entity entity, Entity hitEntity, BlockSnapshot hitBlock, String hitFace, Entity cloud, boolean allowsEmptyCreation) {
        super(entity);
        this.hitEntity = hitEntity;
        this.hitBlock = hitBlock;
        this.hitFace = hitFace;
        this.cloud = cloud;
        this.allowsEmptyCreation = allowsEmptyCreation;
    }

    /** 부딪힌 엔티티. 블록에 맞았으면 null. */
    public Entity hitEntity() { return hitEntity; }

    /** 맞은 블록. 엔티티에 맞았으면 null. */
    public BlockSnapshot hitBlock() { return hitBlock; }

    /** 맞은 면(down, up, north, south, west, east). 블록에 맞은 것이 아니면 null. */
    public String hitFace() { return hitFace; }

    /** 만들어진 효과 구름. 아직 월드에 없다. */
    public Entity cloud() { return cloud; }

    /** 효과가 하나도 없는 구름도 월드에 넣을지. */
    public boolean allowsEmptyCreation() { return allowsEmptyCreation; }

    public void allowsEmptyCreation(boolean allowsEmptyCreation) { this.allowsEmptyCreation = allowsEmptyCreation; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
