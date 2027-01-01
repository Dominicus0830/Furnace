// 바닐라 ThrownEnderpearl: 던진 엔더 진주. 맞은 자리로 주인이 순간이동한다. 플레이어 주인만 낙하 피해 5 를 받고 5% 확률로 엔더마이트가 나온다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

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
        // isAllowedToTeleportOwner(같은 차원): 생물은 살아 있고 자고 있지 않을 때, 그 밖의 엔티티는 살아 있을 때
        if (owner instanceof Player p && !p.isDisconnected() && p.isAlive() && !p.isSleeping()) {
            if (p.vehicle() != null) Entity.dismount(p, org.domi.furnace.api.event.entity.DismountReason.TELEPORT);
            // Paper: 순간이동(PlayerTeleportEvent ENDER_PEARL)을 먼저 하고, 취소되면 진주만 사라진다 — 엔더마이트는 도착한 자리에
            var at = p.pearlTeleport(x(), y(), z());
            if (at == null) {
                discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
                return;
            }
            if (random.nextFloat() < 0.05F && level.gameRule("doMobSpawning") && at.dimension().equals(p.dimension())) {
                Endermite mite = new Endermite(level, level.nextEntityId());
                mite.moveTo(at.x(), at.y(), at.z(), at.yaw(), at.pitch());
                level.addFreshEntity(mite);
            }
            p.vitals().resetFallDistance();
            p.vitals().resetCurrentImpulseContext();
            org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.damager(this), () -> p.vitals().hurt(org.domi.furnace.server.entity.damage.DamageType.FALL, 5.0F));   // Paper fall().customEventDamager(this)
            playTeleportSound();
        } else if (owner instanceof Entity e && (e instanceof LivingEntity le ? le.isAlive() && !le.isSleeping() : e.isAlive())) {
            // 1.21.1: 플레이어가 아닌 주인은 순간이동·낙하 거리 초기화·소리만(엔더마이트·낙하 피해 없음)
            if (e.vehicle() != null) Entity.dismount(e, org.domi.furnace.api.event.entity.DismountReason.TELEPORT);
            // Paper Entity.changeDimension: EntityTeleportEvent 가 정한 자리로, 속도는 그대로. 취소해도 낙하 거리와 소리는 간다
            var to = level.gameEvents().entityChangeDimension(e, new org.domi.furnace.server.plugin.GameEvents.Arrival(e.dimensionKey(), x(), y(), z(), e.yRot(), e.xRot(),
                    e.vx(), e.vy(), e.vz()), null, false);
            if (to != null && !e.isRemoved()) {
                if (to.dimension().equals(e.dimensionKey())) {
                    e.moveTo(to.x(), to.y(), to.z(), to.yaw(), e.xRot());
                    e.setDeltaMovement(to.vx(), to.vy(), to.vz());
                } else {
                    e.changeDimensionTo(to.dimension(), to.x(), to.y(), to.z(), to.yaw(), to.vx(), to.vy(), to.vz(), () -> { });
                }
            }
            e.resetFallDistance();
            playTeleportSound();
        }
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
    }

    /** ThrownEnderpearl.playSound: 진주 자리에서 플레이어 순간이동 소리. */
    private void playTeleportSound() { level.playSound(null, x(), y(), z(), "minecraft:entity.player.teleport", "players", 1.0F, 1.0F); }

    /** Paper fixes.disable-unloaded-chunk-enderpearl-exploit(기본 켬): 저장에서 읽은 진주는 주인을 잊는다. */
    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        forgetOwner();
    }

    /** 같은 설정: 틱하던 진주가 틱 범위를 벗어나도 주인을 잊는다(Paper EntityCallbacks.onTickingEnd). */
    public void forgetOwner() {
        if (level.game().bool(org.domi.furnace.server.config.game.GameKeys.PEARL_EXPLOIT_FIX)) setOwnerUuid(null);
    }
}
