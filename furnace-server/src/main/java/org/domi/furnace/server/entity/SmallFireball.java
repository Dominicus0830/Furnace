// 바닐라 SmallFireball: 블레이즈가 쏘는 작은 불덩이. 맞은 대상을 5초 태우고 5 피해, 블록에 맞으면 옆 빈 칸에 불을 붙인다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.BaseFireBlock;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.SmallFireball")
public class SmallFireball extends Fireball {
    public SmallFireball(ChunkLevel level, int id) { super(EntityType.SMALL_FIREBALL, level, id); }

    @Override public boolean isPickable() { return false; }

    @Override protected boolean hurtByViaBody(Damage source, float amount, Targetable attacker, Entity direct) { return false; }

    /** Paper: 몹이 쏘면 불을 붙이는지는 쏠 때의 mobGriefing 으로 정한다. */
    @Override
    public void launchFrom(Targetable owner, double dx, double dy, double dz) {
        super.launchFrom(owner, dx, dy, dz);
        if (owner instanceof Mob) isIncendiary = level.gameRule("mobGriefing");
    }

    @Override
    protected void onHitEntity(Hit hit) {
        Targetable target = hit.target();
        Targetable owner = getOwner();
        int oldFire = target instanceof Entity e ? e.remainingFireTicks() : target instanceof Player pl ? pl.remainingFireTicks() : 0;
        Combust.byEntity(level, target, this, 5.0F);   // Paper EntityCombustByEntityEvent(작은 불덩이, 대상)
        Damage dmg = new Damage("fireball", true, false, false);
        boolean hurt;
        if (EntityTarget.unwrap(target) instanceof Entity le) hurt = le.hurtByVia(dmg, 5.0F, owner, this);
        else hurt = org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.direct(this), () -> target.hurtByMob(dmg, 5.0F, owner instanceof Mob m ? m : null));   // 플레이어 등: 이벤트 직접 엔티티는 이 투사체(Paper)
        if (!hurt && target instanceof Entity e) e.setRemainingFireTicks(oldFire);
        else if (!hurt && target instanceof Player pl) pl.runOnOwner(() -> pl.setRemainingFireTicks(oldFire));
        else if (hurt) enchantDamageEffects(owner, target);
    }

    @Override
    protected void onHitBlock(Hit hit) {
        super.onHitBlock(hit);   // 바닐라는 먼저 맞은 블록의 onProjectileHit
        if (isIncendiary) {
            Pos pos = hit.blockPos().relative(hit.face());
            if (level.isEmptyBlock(pos) && level.gameEvents().blockIgnite(level.dimension(), pos, this)) level.setBlock(pos, BaseFireBlock.getState(level, pos), 3);
        }
    }

    @Override
    protected void onHit(Hit hit) {
        super.onHit(hit);
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
    }
}
