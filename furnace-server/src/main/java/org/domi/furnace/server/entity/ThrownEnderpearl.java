// 바닐라 ThrownEnderpearl: 던진 엔더 진주. 맞은 자리로 소유자가 순간이동하고 낙하 피해 5 를 받으며, 5% 확률로 엔더마이트가 나온다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.ThrownEnderpearl")
public class ThrownEnderpearl extends ThrowableProjectile {
    public ThrownEnderpearl(ChunkLevel level, int id) { super(EntityType.ENDER_PEARL, level, id); }

    @Override protected String defaultItem() { return "minecraft:ender_pearl"; }

    /** ThrownEnderpearl.tick: 던진 플레이어가 죽어 있고 enderPearlsVanishOnDeath 면 사라진다. */
    @Override
    public void tick() {
        Targetable o = lastOwner();
        if (o == null) o = getOwner();   // 디스크에서 UUID 만 읽은 진주: 같은 레벨에서 찾는다
        if (o instanceof Player p && !p.isDisconnected() && !p.isAlive() && level.gameRule("enderPearlsVanishOnDeath")) {
            discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
            return;
        }
        super.tick();
    }

    @Override
    protected void onHitEntity(Hit hit) {
        Targetable owner = getOwner();
        Damage dmg = new Damage("thrown", false, false, false);
        if (hit.target() instanceof LivingEntity le) le.hurtByVia(dmg, 0.0F, owner, this);
        else org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.direct(this), () -> hit.target().hurtByMob(dmg, 0.0F, owner instanceof Mob m ? m : null));   // 플레이어 등: 이벤트 직접 엔티티는 이 투사체(Paper)
    }

    @Override
    protected void onHit(Hit hit) {
        super.onHit(hit);
        for (int i = 0; i < 32; i++) {   // 입자는 클라이언트 몫이지만 인자 평가로 엔티티 난수는 서버에서도 쓰인다
            random.nextDouble();
            random.nextGaussian();
            random.nextGaussian();
        }
        Targetable owner = getOwner();
        if (owner instanceof LivingEntity le && le.isAlive()) {
            if (random.nextFloat() < 0.05F && level.gameRule("doMobSpawning")) {
                Endermite mite = new Endermite(level, level.nextEntityId());
                mite.moveTo(le.x(), le.y(), le.z(), le.yRot(), le.xRot());
                level.addFreshEntity(mite);
            }
            le.teleportTo(x(), y(), z());
            le.resetFallDistance();
            org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.damager(this), () -> le.hurt(new Damage("fall", false, false, false), 5.0F));
        }
        if (owner instanceof Player p && !p.isDisconnected()) {
            if (random.nextFloat() < 0.05F && level.gameRule("doMobSpawning")) {
                Endermite mite = new Endermite(level, level.nextEntityId());
                mite.moveTo(p.x(), p.y(), p.z(), p.yaw(), p.pitch());
                level.addFreshEntity(mite);
            }
            p.teleportTo(x(), y(), z());
            p.vitals().resetFallDistance();
            org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.damager(this), () -> p.vitals().hurt(org.domi.furnace.server.entity.damage.DamageType.FALL, 5.0F));   // Paper fall().customEventDamager(this)
        }
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
    }
}
