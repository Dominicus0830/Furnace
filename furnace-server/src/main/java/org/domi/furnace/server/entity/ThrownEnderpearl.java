// 바닐라 ThrownEnderpearl: 던진 엔더 진주. 맞은 자리로 주인이 순간이동한다. 플레이어 주인만 낙하 피해 5 를 받고 5% 확률로 떠난 자리에 엔더마이트가 나온다.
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

    /** ThrownEnderpearl.changeDimension: 주인이 있는 차원을 떠나면 주인을 잊는다(SPIGOT-6113). */
    @Override
    protected void beforeDimensionChange(String to) {
        Targetable o = getOwner();
        String at = o instanceof Player p ? p.dimension() : o instanceof Entity e ? e.dimensionKey() : null;
        if (at != null && !at.equals(to)) setOwnerUuid(null);
    }

    /**
     * 관문에 든 진주 대신 갈 주인(TheEndGatewayBlockEntity.teleportEntity 의 getOwner), 없으면 null. 다른 region 에 있는 몹 주인은 여기서 옮길 수 없어
     * 없는 것으로 본다(진주가 건너가고, 떨어진 자리로 주인이 간다).
     */
    public Rider ownerToSend() {
        Targetable o = getOwner();
        if (o instanceof Player p) return p.isDisconnected() ? null : p;
        return o instanceof Entity e && e.level() == level ? e : null;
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
        if (owner instanceof Player p) {
            if (!p.isDisconnected() && p.dimension().equals(level.dimension()) && !p.isSleeping()) teleportPlayer(p);
        } else if (owner instanceof Entity e) {   // 플레이어가 아닌 주인: 이벤트·낙하 피해·엔더마이트 없이 자리만
            e.teleportTo(x(), y(), z());
            e.resetFallDistance();
        }
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
    }

    /** Paper disable-unloaded-chunk-enderpearl-exploit(기본 켬, fixes 묶음에서 끔): 불러온 진주는 주인을 잊는다. */
    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        if (level.game().bool(org.domi.furnace.server.config.game.GameKeys.PEARL_EXPLOIT_FIX)) setOwner(null);
    }

    /** PlayerTeleportEvent(ENDER_PEARL — 취소면 아무 일도 없다) → 5% 엔더마이트(떠나기 전 자리에) → 탈것에서 내림 → 순간이동 → 낙하 피해 5. */
    private void teleportPlayer(Player p) {
        var to = p.askPearlTeleport(x(), y(), z());
        if (to == null) return;
        if (random.nextFloat() < 0.05F && level.gameRule("doMobSpawning")) {
            Endermite mite = new Endermite(level, level.nextEntityId());
            mite.moveTo(p.x(), p.y(), p.z(), p.yaw(), p.pitch());
            level.addFreshEntity(mite);
        }
        if (p.vehicle() != null) Entity.dismount(p, org.domi.furnace.api.event.entity.DismountReason.TELEPORT);
        p.correctTo(to.x(), to.y(), to.z(), to.yaw(), to.pitch());
        p.vitals().resetFallDistance();
        org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.damager(this), () -> p.vitals().hurt(org.domi.furnace.server.entity.damage.DamageType.FALL, 5.0F));   // Paper entityDamage = this
    }
}
