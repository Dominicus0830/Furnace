// 밀림 이벤트 짝(Paper CraftEventFactory.callEntityKnockbackEvent): Furnace EntityKnockbackEvent 하나 → Bukkit EntityKnockbackEvent(원인 엔티티가 있으면
// EntityKnockbackByEntityEvent)와 Paper EntityKnockbackEvent(때린 엔티티가 있으면 EntityKnockbackByEntityEvent). 두 처리기 목록이 따로라 짝도 둘이다.
// Bukkit 쪽은 최종 속도(지금 속도 + 더할 벡터)를 고치게 하고 되돌릴 때 (최종 − 지금)으로 더할 벡터를 구한다. Paper 쪽은 더할 벡터를 바로 고친다.
// 취소는 두 짝이 같은 Furnace 취소를 나눠 쓴다(Paper 도 Bukkit 결과를 Paper 이벤트의 취소로 넘긴다).
package org.domi.furnace.compat.paper;

import org.bukkit.util.Vector;
import org.domi.furnace.api.event.entity.EntityKnockbackEvent;

final class KnockbackMappings {

    private KnockbackMappings() {}

    private static Vector vec(double[] v) { return new Vector(v[0], v[1], v[2]); }

    /** Vector.equals 는 오차(1e-6)를 두고 비교해 작은 변경을 놓친다 — 정확히 비교한다. */
    private static boolean same(Vector a, Vector b) { return a.getX() == b.getX() && a.getY() == b.getY() && a.getZ() == b.getZ(); }

    private static Vector finalOf(EntityKnockbackEvent f) { return vec(f.velocity()).add(vec(f.knockback())); }

    static void register() {
        EventBridge.reg(EntityKnockbackEvent.class, org.bukkit.event.entity.EntityKnockbackEvent.class,
                f -> {
                    if (!(Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity target)) return null;
                    var cause = org.bukkit.event.entity.EntityKnockbackEvent.KnockbackCause.valueOf(f.cause().name());
                    var attacker = f.attacker() == null ? null : Compat.entity(f.attacker());
                    Vector delta = vec(f.knockback());
                    return attacker != null
                            ? new org.bukkit.event.entity.EntityKnockbackByEntityEvent(target, attacker, cause, f.force(), delta, finalOf(f))
                            : new org.bukkit.event.entity.EntityKnockbackEvent(target, cause, f.force(), delta, finalOf(f));
                },
                (f, b) -> {
                    Vector fin = b.getFinalKnockback();
                    if (same(fin, finalOf(f))) return;
                    Vector d = fin.subtract(vec(f.velocity()));
                    f.setKnockback(d.getX(), d.getY(), d.getZ());
                },
                (f, b) -> b.setFinalKnockback(finalOf(f)));
        EventBridge.reg(EntityKnockbackEvent.class, io.papermc.paper.event.entity.EntityKnockbackEvent.class,
                f -> {
                    if (!(Compat.entity(f.entity()) instanceof org.bukkit.entity.LivingEntity target)) return null;
                    var cause = io.papermc.paper.event.entity.EntityKnockbackEvent.Cause.valueOf(f.cause().name());
                    var damager = f.damager() == null ? null : Compat.entity(f.damager());
                    Vector delta = vec(f.knockback());
                    return damager != null
                            ? new com.destroystokyo.paper.event.entity.EntityKnockbackByEntityEvent(target, damager, cause, (float) f.force(), delta)
                            : new io.papermc.paper.event.entity.EntityKnockbackEvent(target, cause, delta);
                },
                (f, b) -> {
                    Vector k = b.getKnockback();
                    if (same(k, vec(f.knockback()))) return;
                    f.setKnockback(k.getX(), k.getY(), k.getZ());
                },
                (f, b) -> b.setKnockback(vec(f.knockback())));
        // Paper Entity.push(…, 때린 쪽): 위 Paper 이벤트의 하위라 처리기 목록을 같이 쓴다
        EventBridge.reg(org.domi.furnace.api.event.entity.EntityPushedByAttackEvent.class, io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent.class,
                f -> {
                    var target = Compat.entity(f.entity());
                    return target == null ? null : new io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent(target,
                            io.papermc.paper.event.entity.EntityKnockbackEvent.Cause.PUSH, Compat.entity(f.pusher()), vec(f.knockback()));
                },
                (f, b) -> {
                    Vector k = b.getKnockback();
                    if (!same(k, vec(f.knockback()))) f.setKnockback(k.getX(), k.getY(), k.getZ());
                },
                (f, b) -> b.setKnockback(vec(f.knockback())));
    }
}
