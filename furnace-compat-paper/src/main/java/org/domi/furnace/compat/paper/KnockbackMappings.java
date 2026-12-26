// 밀림 이벤트 짝(1.20.1 Paper): 때린 쪽이 있는 밀림은 EntityKnockbackByEntityEvent(세기·더할 벡터), Entity.push(…, 때린 쪽)은
// EntityPushedByEntityAttackEvent. 1.20.1 에는 Bukkit EntityKnockbackEvent 가 없다.
package org.domi.furnace.compat.paper;

import org.bukkit.util.Vector;
import org.domi.furnace.api.event.entity.EntityKnockbackEvent;

final class KnockbackMappings {

    private KnockbackMappings() {}

    private static Vector vec(double[] v) { return new Vector(v[0], v[1], v[2]); }

    /** Vector.equals 는 오차(1e-6)를 두고 비교해 작은 변경을 놓친다 — 정확히 비교한다. */
    private static boolean same(Vector a, Vector b) { return a.getX() == b.getX() && a.getY() == b.getY() && a.getZ() == b.getZ(); }

    static void register() {
        EventBridge.reg(EntityKnockbackEvent.class, com.destroystokyo.paper.event.entity.EntityKnockbackByEntityEvent.class,
                f -> {
                    if (f.cause() == EntityKnockbackEvent.Cause.EXPLOSION) return null;   // 1.20.1 은 LivingEntity.knockback 에서만 부른다
                    if (!(Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity target)) return null;
                    var damager = f.damager() == null ? null : Compat.entity(f.damager());
                    return damager == null ? null
                            : new com.destroystokyo.paper.event.entity.EntityKnockbackByEntityEvent(target, damager, (float) f.force(), vec(f.knockback()));
                },
                (f, b) -> {
                    Vector k = b.getAcceleration();
                    if (same(k, vec(f.knockback()))) return;
                    f.setKnockback(k.getX(), k.getY(), k.getZ());
                },
                (f, b) -> {
                    Vector v = vec(f.knockback());
                    b.getAcceleration().setX(v.getX()).setY(v.getY()).setZ(v.getZ());
                });
        // Paper Entity.push(…, 때린 쪽): 위 이벤트의 상위라 처리기 목록을 같이 쓴다
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityPushedByAttackEvent.class, io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent.class,
                f -> {
                    var target = Compat.entity(f.entity());
                    return target == null ? null : new io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent(target,
                            Compat.entity(f.pusher()), vec(f.knockback()));
                },
                (f, b) -> {
                    Vector k = b.getAcceleration();
                    if (!same(k, vec(f.knockback()))) f.setKnockback(k.getX(), k.getY(), k.getZ());
                },
                (f, b) -> {
                    Vector v = vec(f.knockback());
                    b.getAcceleration().setX(v.getX()).setY(v.getY()).setZ(v.getZ());
                });
    }
}
