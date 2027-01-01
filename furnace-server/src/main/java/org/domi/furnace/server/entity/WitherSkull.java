// 바닐라 WitherSkull: 위더가 쏘는 해골 머리. 맞으면 피해(소유자가 생물이면 8 — 죽이면 소유자 회복 5, 아니면 마법 5)와 위더 효과, 반경 1 폭발.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.WitherSkull")
public class WitherSkull extends AbstractHurtingProjectile {
    public static final int DATA_DANGEROUS = EntityDataIds.WitherSkull_DATA_DANGEROUS;

    public WitherSkull(ChunkLevel level, int id) { super(EntityType.WITHER_SKULL, level, id); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_DANGEROUS, SetEntityData.SERIALIZER_BOOLEAN, false);
    }

    public boolean isDangerous() { return (Boolean) entityData.get(DATA_DANGEROUS); }

    public void setDangerous(boolean b) { entityData.set(DATA_DANGEROUS, b); }

    /** WitherSkull.getBlockExplosionResistance: 푸른 해골은 위더가 못 부수는 것 말고는 저항을 0.8 까지만 본다. */
    @Override
    public float blockExplosionResistance(ChunkLevel level, org.domi.furnace.server.block.Pos pos, int state, float resistance) {
        return isDangerous() && WitherBoss.canDestroy(state) ? Math.min(0.8F, resistance) : resistance;
    }

    @Override protected float getInertia() { return isDangerous() ? 0.73F : super.getInertia(); }

    @Override protected boolean shouldBurn() { return false; }

    @Override protected boolean hurtBody(Damage source, float amount) { return false; }

    @Override
    protected void onHitEntity(Hit hit) {
        Targetable target = hit.target();
        Targetable owner = getOwner();
        boolean hurt;
        if (owner instanceof LivingEntity ownerLiving) {
            Damage dmg = new Damage("wither_skull", false, false, false);
            hurt = EntityTarget.unwrap(target) instanceof Entity le ? le.hurtByVia(dmg, 8.0F, owner, this)
                    : org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.direct(this), () -> target.hurtByMob(dmg, 8.0F, owner instanceof Mob m ? m : null));
            if (hurt && !target.isAlive()) ownerLiving.heal(5.0F, org.domi.furnace.api.event.entity.EntityRegainHealthEvent.RegainReason.WITHER);
        } else {
            Damage magic = new Damage("magic", false, false, false);
            // 바닐라 magic()(직접 엔티티 없음), Paper 는 customEventDamager(this) — 플러그인 이벤트의 때린 쪽만 이 해골
            hurt = org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.damager(this),
                    () -> EntityTarget.unwrap(target) instanceof Entity le ? le.hurtBy(magic, 5.0F, null) : target.hurtByMob(magic, 5.0F, null));
        }
        if (hurt) {
            int seconds = switch (level.difficulty()) {
                case 2 -> 10;
                case 3 -> 40;
                default -> 0;
            };
            if (seconds > 0) {
                MobEffectInstance eff = new MobEffectInstance(MobEffect.WITHER, 20 * seconds, 1);
                if (target instanceof LivingEntity le) le.addEffect(eff, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.ATTACK);
                else if (target instanceof Player p) p.vitals().addEffect(eff, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.ATTACK);
            }
        }
    }

    @Override
    protected void onHit(Hit hit) {
        super.onHit(hit);
        var prime = level.gameEvents().explosionPrime(this, 1.0F, false);   // Paper: 취소해도 해골은 사라진다
        if (prime != null) level.explode(this, x(), y(), z(), prime.radius(), prime.fire(), level.destroyType("MOB"));
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("dangerous", isDangerous());
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("dangerous")) setDangerous(tag.getBoolean("dangerous"));
    }

    @Override public boolean isOnFire() { return false; }
}
