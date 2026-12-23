// 경험치 병이 깨져 경험치를 떨어뜨리기 직전에 병을 가진 region 스레드에서 불린다. 취소할 수 없고, 경험치를 0 으로 두면 떨어뜨리지 않는다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.world.BlockSnapshot;

public final class ExpBottleEvent extends EntityEvent {

    private final Entity hitEntity;
    private final BlockSnapshot hitBlock;
    private final String hitFace;
    private int experience;
    private boolean showEffect;

    public ExpBottleEvent(Entity entity, Entity hitEntity, BlockSnapshot hitBlock, String hitFace, int experience, boolean showEffect) {
        super(entity);
        this.hitEntity = hitEntity;
        this.hitBlock = hitBlock;
        this.hitFace = hitFace;
        this.experience = experience;
        this.showEffect = showEffect;
    }

    /** 부딪힌 엔티티. 블록에 맞았으면 null. */
    public Entity hitEntity() { return hitEntity; }

    /** 맞은 블록. 엔티티에 맞았으면 null. */
    public BlockSnapshot hitBlock() { return hitBlock; }

    /** 맞은 면(down, up, north, south, west, east). 블록에 맞은 것이 아니면 null. */
    public String hitFace() { return hitFace; }

    /** 떨어뜨릴 경험치. */
    public int experience() { return experience; }

    public void experience(int experience) { this.experience = experience; }

    /** 깨지는 입자와 소리를 낼지. */
    public boolean showEffect() { return showEffect; }

    public void showEffect(boolean showEffect) { this.showEffect = showEffect; }
}
