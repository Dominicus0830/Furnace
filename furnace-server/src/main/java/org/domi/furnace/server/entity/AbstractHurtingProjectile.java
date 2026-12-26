// 바닐라 AbstractHurtingProjectile: 틱마다 정해진 방향의 힘(power)을 더해 빨라지는 투사체(불덩이·해골 머리). 속도 0 에서 출발하고 중력은 받지 않는다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.AbstractHurtingProjectile")
public abstract class AbstractHurtingProjectile extends Projectile {

    /** 바닐라 AbstractHurtingProjectile.canHitEntity: 대상이 noPhysics 면 못 맞힌다. */
    @Override
    protected boolean canHit(Object t) { return super.canHit(t) && !targetNoPhysics(t); }
    /** 틱마다 속도에 더하는 힘. */
    public double xPower, yPower, zPower;
    /** Paper bukkitYield·isIncendiary(Bukkit Explosive): 큰 불덩이 폭발 세기·불. 큰 불덩이는 저장된 ExplosionPower·가스트 세기를 따른다. */
    public float bukkitYield = 1.0F;
    public boolean isIncendiary = true;

    protected AbstractHurtingProjectile(EntityType type, ChunkLevel level, int id) { super(type, level, id); }

    /** (x, y, z)에서 (dx, dy, dz) 쪽으로 출발한다(속도는 0 이고 힘만 정해진다). */
    public void launch(double x, double y, double z, double dx, double dy, double dz) {
        moveTo(x, y, z, yRot(), xRot());
        setDirection(dx, dy, dz);
    }

    /** Paper setDirection: 힘 = 단위 방향 × 0.1. 길이가 0 이면 그대로 둔다. */
    public void setDirection(double dx, double dy, double dz) {
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len == 0.0) return;
        xPower = dx / len * 0.1;
        yPower = dy / len * 0.1;
        zPower = dz / len * 0.1;
    }

    /** 소유자 위치에서 출발하고 소유자의 방향을 따른다. */
    public void launchFrom(Targetable owner, double mx, double my, double mz) {
        launch(owner.x(), owner.y(), owner.z(), mx, my, mz);
        setOwner(owner);
        if (owner instanceof Entity e) {
            setYRot(e.yRot());
            setXRot(e.xRot());
        } else if (owner instanceof Player p) {
            setYRot(p.yaw());
            setXRot(p.pitch());
        }
    }

    protected boolean shouldBurn() { return true; }

    protected float getInertia() { return 0.95F; }

    @Override
    public void tick() {
        Targetable owner = getOwner();
        if ((owner == null || !removed(owner)) && level.hasChunkAt(blockPosition())) {
            super.tick();
            if (shouldBurn()) igniteForSeconds(1.0F);   // 바닐라·Paper: 1초(20틱) 붙임 — Paper 는 매 틱 EntityCombustEvent
            Hit hit = findHit(x(), y(), z(), x() + vx(), y() + vy(), z() + vz());
            if (hit != null) preOnHit(hit);
            checkInsideBlocks();
            double dx = vx(), dy = vy(), dz = vz();
            double nx = x() + dx, ny = y() + dy, nz = z() + dz;
            rotateTowardsMovement(0.2F);
            float inertia = isInWater() ? 0.8F : getInertia();
            setDeltaMovement((dx + xPower) * inertia, (dy + yPower) * inertia, (dz + zPower) * inertia);
            setPos(nx, ny, nz);
        } else {
            discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
        }
    }

    @Override public boolean isPickable() { return true; }

    @Override public float getPickRadius() { return 1.0F; }

    /** 1.20.1 hurt: 때린 엔티티가 보는 쪽으로 튕겨 나가고 주인이 때린 쪽으로 바뀐다. 때린 엔티티가 없으면 거짓. */
    @Override protected boolean hurtBody(Damage source, float amount) { return hurtBy(source, amount, null); }

    @Override protected boolean hurtByBody(Damage source, float amount, Targetable attacker) { return hurtByViaBody(source, amount, attacker, null); }

    @Override
    protected boolean hurtByViaBody(Damage source, float amount, Targetable attacker, Entity direct) {
        if (isInvulnerableTo(source)) return false;
        markHurt();
        Entity arrow = attacker == null && direct instanceof AbstractArrow ? direct : null;   // 주인 없는 화살은 화살 자신이 때린 쪽이다
        if (attacker == null && arrow == null || nonLivingDamageCancelled(source, amount, attacker, false, false)) return false;
        double[] look = arrow == null ? lookOf(attacker) : org.domi.furnace.server.block.Clip.viewVector(arrow.xRot(), arrow.yRot());
        setDeltaMovement(look[0], look[1], look[2]);
        xPower = look[0] * 0.1;
        yPower = look[1] * 0.1;
        zPower = look[2] * 0.1;
        if (arrow == null) setOwner(attacker);
        else setOwnerUuid(arrow.uuid());
        return true;
    }

    /** 1.20.1 getAddEntityPacket: 속도 칸에 힘을 싣는다(클라이언트가 이것으로 힘을 정한다). */
    @Override
    public org.domi.furnace.server.net.protocol.Packet customSpawnPacket() {
        return new org.domi.furnace.server.net.protocol.play.AddEntity(id(), uuid(), type().id(), x(), y(), z(), EntityTracker.angle(xRot()), EntityTracker.angle(yRot()), 0,
                getOwner() instanceof Rider r ? r.id() : 0, xPower, yPower, zPower);
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        NbtList power = new NbtList(NbtIo.TAG_DOUBLE);
        power.add(xPower);
        power.add(yPower);
        power.add(zPower);
        tag.putList("power", power);
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        NbtList power = tag.getList("power", NbtIo.TAG_DOUBLE);
        if (power.size() == 3) {
            xPower = ((Number) power.get(0)).doubleValue();
            yPower = ((Number) power.get(1)).doubleValue();
            zPower = ((Number) power.get(2)).doubleValue();
        }
    }
}
