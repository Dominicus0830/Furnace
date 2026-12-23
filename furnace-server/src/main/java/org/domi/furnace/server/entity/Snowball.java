// 바닐라 Snowball: 던진 눈덩이. 맞은 대상에게 피해 0(블레이즈는 3)을 주고 사라진다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.Snowball")
public class Snowball extends ThrowableProjectile {
    public Snowball(ChunkLevel level, int id) { super(EntityType.SNOWBALL, level, id); }

    @Override protected String defaultItem() { return "minecraft:snowball"; }

    @Override
    protected void onHitEntity(Hit hit) {
        Targetable target = hit.target();
        Targetable owner = getOwner();
        float damage = target instanceof Blaze ? 3.0F : 0.0F;
        Damage dmg = new Damage("thrown", false, false, false);
        if (EntityTarget.unwrap(target) instanceof Entity le) le.hurtByVia(dmg, damage, owner, this);
        else org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.direct(this), () -> target.hurtByMob(dmg, damage, owner instanceof Mob m ? m : null));   // 플레이어 등: 이벤트 직접 엔티티는 이 투사체(Paper)
    }

    @Override
    protected void onHit(Hit hit) {
        super.onHit(hit);
        broadcastEntityEvent((byte) 3);
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
    }
}
