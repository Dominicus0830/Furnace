package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.Pos;

/** 투사체가 {@link Targetable} 이 아닌 엔티티(엔드 수정·배·수레·액자 …)를 맞출 때 쓰는 껍데기(Hit 는 Targetable 만 가진다). */
public final class EntityTarget implements Targetable {
    final Entity entity;

    EntityTarget(Entity entity) { this.entity = entity; }

    public Entity entity() { return entity; }

    /** Entity.getEyeHeight() — float 그대로(eyeY − y 는 반올림이 다르다). */
    public static float eyeHeight(Targetable t) {
        return t instanceof Player p ? p.eyeHeight() : unwrap(t) instanceof Entity e ? e.eyeHeight() : (float) (t.eyeY() - t.y());
    }

    /** 껍데기면 안의 엔티티, 아니면 그대로. */
    public static Object unwrap(Object t) { return t instanceof EntityTarget w ? w.entity : t; }

    @Override public int id() { return entity.id(); }
    @Override public double x() { return entity.x(); }
    @Override public double y() { return entity.y(); }
    @Override public double z() { return entity.z(); }
    @Override public double eyeY() { return entity.eyeY(); }
    @Override public float bbWidth() { return entity.bbWidth(); }
    @Override public float bbHeight() { return entity.bbHeight(); }
    @Override public AABB boundingBox() { return entity.boundingBox(); }
    @Override public Pos blockPosition() { return entity.blockPosition(); }
    @Override public boolean isAlive() { return !entity.isRemoved(); }
    @Override public boolean canBeSeenAsEnemy() { return false; }
    @Override public boolean canBeSeenByAnyone() { return false; }   // LivingEntity 가 아니라 대상 조건에 들 수 없다
    @Override public double visibilityPercent(Entity looker) { return 1.0; }
    @Override public boolean isPlayer() { return false; }
    @Override public boolean hurtByMob(Entity.Damage source, float amount, Mob attacker) { return entity.hurtBy(source, amount, attacker); }
    @Override public void knockback(double strength, double dx, double dz) {}
    @Override public org.domi.furnace.api.text.Text displayName() { return entity.displayName(); }
    @Override public boolean isPickable() { return entity.canBeHitByProjectile(); }
}
