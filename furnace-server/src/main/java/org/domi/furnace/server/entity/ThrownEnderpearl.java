// 바닐라 ThrownEnderpearl: 던진 엔더 진주. 맞은 자리로 주인이 순간이동한다. 플레이어 주인만 낙하 피해 5 를 받고 5% 확률로 엔더마이트가 나온다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.ThrownEnderpearl")
public class ThrownEnderpearl extends ThrowableProjectile {
    public ThrownEnderpearl(ChunkLevel level, int id) { super(EntityType.ENDER_PEARL, level, id); }

    @Override protected String defaultItem() { return "minecraft:ender_pearl"; }

    /** ThrownEnderpearl.tick: 던진 플레이어가 죽어 있으면 사라진다. */
    @Override
    public void tick() {
        Targetable o = lastOwner();
        if (o == null) o = getOwner();   // 디스크에서 UUID 만 읽은 진주: 같은 레벨에서 찾는다
        if (o instanceof Player p && !p.isDisconnected() && !p.isAlive()) {
            discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
            return;
        }
        super.tick();
    }

    @Override
    protected void onHitEntity(Hit hit) {
        Targetable owner = getOwner();
        Damage dmg = new Damage("thrown", false, false, false);
        if (EntityTarget.unwrap(hit.target()) instanceof Entity le) le.hurtByVia(dmg, 0.0F, owner, this);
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
        if (isRemoved()) return;
        Targetable owner = getOwner();
        if (owner instanceof Player p && !p.isDisconnected() && p.isAlive() && !p.isSleeping()) {
            // Paper: PlayerTeleportEvent(ENDER_PEARL) 를 먼저 묻고, 취소되면 진주만 사라진다. 엔더마이트는 떠나는 자리에 나온다
            p.pearlTeleport(x(), y(), z(), () -> {
                if (random.nextFloat() < 0.05F && level.gameRule("doMobSpawning")) {
                    Endermite mite = new Endermite(level, level.nextEntityId());
                    mite.moveTo(p.x(), p.y(), p.z(), p.yaw(), p.pitch());
                    level.addFreshEntity(mite);
                }
                if (p.vehicle() != null) Entity.dismount(p, org.domi.furnace.api.event.entity.DismountReason.TELEPORT);
            }, () -> {
                p.vitals().resetFallDistance();
                org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.damager(this), () -> p.vitals().hurt(org.domi.furnace.server.entity.damage.DamageType.FALL, 5.0F));   // Paper CraftEventFactory.entityDamage = 진주
            });
        } else if (owner instanceof Entity e) {
            // 플레이어가 아닌 주인: 그 자리로 옮기고 낙하 거리만 지운다(이벤트·엔더마이트·낙하 피해 없음, 탄 채로)
            e.teleportTo(x(), y(), z());
            e.resetFallDistance();
        }
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
    }

    /** Paper disable-unloaded-chunk-enderpearl-exploit(기본 켬): 불러온 진주는 주인을 잊는다. */
    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        setOwner(null);
    }

}
