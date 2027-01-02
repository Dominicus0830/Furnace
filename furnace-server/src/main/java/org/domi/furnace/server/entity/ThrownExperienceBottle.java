// 바닐라 ThrownExperienceBottle: 던진 경험치 병. 맞으면 유리 깨지는 효과와 함께 경험치 3~10 을 떨군다. 중력 0.07.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.ThrownExperienceBottle")
public class ThrownExperienceBottle extends ThrowableProjectile {
    public ThrownExperienceBottle(ChunkLevel level, int id) { super(EntityType.EXPERIENCE_BOTTLE, level, id); }

    @Override protected String defaultItem() { return "minecraft:experience_bottle"; }

    @Override protected double defaultGravity() { return 0.07; }

    @Override
    protected void onHit(Hit hit) {
        super.onHit(hit);
        // Paper ExpBottleEvent: 경험치를 먼저 뽑고 처리기가 바꾼 값과 효과 표시를 쓴다
        var use = level.gameEvents().expBottle(this, hit, 3 + level.random().nextInt(5) + level.random().nextInt(5));
        if (use.showEffect()) level.levelEvent(null, 2002, blockPosition(), -13083194);   // 물의 색(불투명 0xFF385DC6)
        // 맞은 블록 면 쪽으로(엔티티에 맞으면 날아온 반대쪽으로) 맞은 자리에서 튄다
        double dx = -vx(), dy = -vy(), dz = -vz();
        if (!hit.isEntity()) {
            dx = org.domi.furnace.server.block.Dir.DX[hit.face()];
            dy = org.domi.furnace.server.block.Dir.DY[hit.face()];
            dz = org.domi.furnace.server.block.Dir.DZ[hit.face()];
        }
        ExperienceOrb.awardWithDirection(level, hit.x(), hit.y(), hit.z(), dx, dy, dz, use.experience(), ExperienceOrb.EXP_BOTTLE,
                ExperienceOrb.uuidOf(getOwner()), uuid());
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
    }
}
