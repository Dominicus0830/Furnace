// 바닐라 MaceItem: 스매시 조건(낙하 > 1.5, 겉날개 비행 아님)·낙하 거리 기반 추가 피해·착지 충격파 knockback.
// 밀도(density)의 낙하 1칸당 +0.5×레벨(smash_damage_per_fallen_block)은 여기서 합산한다.
// 1.21.3: 철퇴를 든 생물이면 누구나 내려찍고(몹 포함), 그때 피해 유형은 mace_smash 다.
// 소유권: 때리는 쪽의 region 스레드에서만 부른다(주변 몹·플레이어를 같은 region 에서 민다).
// 차이(가정): 플레이어 넉백 저항은 방어구 합 근사, w.players() 는 호출 region 의 플레이어만, 레벨 이벤트 위치는 대상 getOnPos 근사.
// 착지 추가 입자(setSpawnExtraParticlesOnFall → dust_pillar)는 땅 위의 대상을 때릴 때 켜고 Region.processMoves 의 착지에서 뿌린다.
// 차이: 낙하-폭발 발전 과제(FALL_AFTER_EXPLOSION)는 아직 없다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.item.ItemTools;

import java.util.ArrayList;
import java.util.List;

public final class MaceSmash {
    private MaceSmash() {}


    public static boolean isMace(ItemStack s) { return !s.isEmpty() && ItemTools.itemName(s).equals("minecraft:mace"); }

    /** MaceItem.canSmashAttack(attacker): 낙하 거리 > 1.5 이고 겉날개 비행 중이 아니다. */
    public static boolean canSmash(Targetable a) {
        return fallDistance(a) > 1.5 && !(a instanceof Player p ? p.isFallFlying() : ((Entity) a).isFallFlyingFlag());
    }

    private static double fallDistance(Targetable a) { return a instanceof Player p ? p.vitals().fallDistance() : ((Entity) a).fallDistance; }

    /** Item.getDamageSource(attacker) 의 피해 유형: 철퇴로 내려찍으면 mace_smash, 아니면 fallback. */
    static DamageType damageType(Targetable a, ItemStack weapon, DamageType fallback) { return isMace(weapon) && canSmash(a) ? DamageType.MACE_SMASH : fallback; }

    /** 낙하 거리 f 의 기본 보너스: ≤3 → 4f, ≤8 → 12 + 2(f-3), 그 위 → 22 + f - 8. */
    static double baseBonus(double f) {
        if (f <= 3.0) return 4.0 * f;
        if (f <= 8.0) return 12.0 + 2.0 * (f - 3.0);
        return 22.0 + f - 8.0;
    }

    /** smash_damage_per_fallen_block: 밀도 레벨 L 이면 0.5F + 0.5F × (L-1). */
    static float densityPerBlock(ItemStack weapon) {
        int l = ItemTools.enchantmentLevel(weapon, "minecraft:density");
        return l > 0 ? 0.5F + 0.5F * (l - 1) : 0.0F;
    }

    /** MaceItem.getAttackDamageBonus(target, damage, source): 철퇴가 아니거나 스매시 조건이 아니면 0. */
    public static float attackDamageBonus(Targetable a, ItemStack weapon) {
        if (!isMace(weapon) || !canSmash(a)) return 0.0F;
        double f = fallDistance(a);
        return (float) (baseBonus(f) + Math.max(0.0F, densityPerBlock(weapon)) * f);
    }

    /**
     * MaceItem.hurtEnemy (플레이어가 맞힌 뒤): 충격 맥락을 잡고 위로 0.01 속도를 보내며 소리를 내고 주변을 민다.
     */
    public static void hurtEnemy(PlayerMelee.World w, Player p, ItemStack weapon, Targetable target) {
        if (!isMace(weapon)) return;
        ChunkLevel level = w.level();
        boolean smash = canSmash(p);
        if (level != null) smash = level.gameEvents().smashAttack(p, target instanceof Rider r ? r : null, weapon, smash);
        if (!smash) return;
        var v = p.vitals();
        double[] pos = {p.x(), p.y(), p.z()};
        double[] cur = v.currentImpulsePos();
        if (v.isIgnoringFallDamageFromCurrentImpulse() && cur != null) {
            if (cur[1] > p.y()) v.setCurrentImpulsePos(pos);
        } else {
            v.setCurrentImpulsePos(pos);
        }
        v.setIgnoreFallDamageFromCurrentImpulse(true);
        p.setVelocityYAndSendNow((double) 0.01F);   // 속도 Y 를 0.01 로(서버 속도) 하고 바로 보낸다
        if (onGroundOf(target)) v.setSpawnExtraParticlesOnFall(true);   // 땅 위 대상: 다음 착지에 먼지 기둥 입자(ServerPlayer.checkFallDamage)
        if (level == null) return;
        level.playSound(null, p.x(), p.y(), p.z(), sound(p, target), "players", 1.0F, 1.0F);
        knockback(level, w.players(), p, target);
    }

    /** MaceItem.hurtEnemy 의 몹 쪽(Mob.doHurtTarget 이 부른다): 속도 Y 를 0.01 로 하고 소리와 충격파. 낙하 거리는 그대로 둔다(postHurtEnemy 는 플레이어 공격만). */
    static void hurtEnemy(Mob m, ItemStack weapon, Targetable target) {
        if (!isMace(weapon)) return;
        if (!m.level().gameEvents().smashAttack(m, target instanceof Rider r ? r : null, weapon, canSmash(m))) return;
        m.setDeltaMovement(m.vx(), (double) 0.01F, m.vz());
        m.level().playSound(null, m.x(), m.y(), m.z(), sound(m, target), m.soundSource(), 1.0F, 1.0F);
        List<Player> players = new ArrayList<>();
        m.level().forEachPlayerIn(target.boundingBox().inflate(3.5), players::add);
        knockback(m.level(), players, m, target);
    }

    private static String sound(Targetable a, Targetable target) {
        if (!onGroundOf(target)) return "minecraft:item.mace.smash_air";
        return fallDistance(a) > 5.0F ? "minecraft:item.mace.smash_ground_heavy" : "minecraft:item.mace.smash_ground";
    }

    private static boolean onGroundOf(Targetable t) {
        if (t instanceof Entity e) return e.onGround();
        if (t instanceof Player pl) return pl.onGround();
        return false;
    }

    /** MaceItem.knockback: 대상 상자를 3.5 넓힌 안, 대상에서 3.5 이내의 살아 있는 것들을 대상 기준 바깥쪽으로 민다. */
    private static void knockback(ChunkLevel level, Iterable<Player> players, Targetable p, Targetable target) {
        level.levelEvent(null, 2013, new Pos((int) Math.floor(target.x()), (int) Math.floor(target.y() - 1.0E-5), (int) Math.floor(target.z())), 750);
        AABB box = target.boundingBox().inflate(3.5);
        boolean heavy = fallDistance(p) > 5.0F;
        for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, box, e -> eligible(p, target, e))) {
            push(le, le.x() - target.x(), le.y() - target.y(), le.z() - target.z(), heavy, le.attributeValue(Attribute.KNOCKBACK_RESISTANCE));
        }
        for (Player o : players) {
            if (o == p || o == target || p.isAlliedTo(o) || !o.isAlive() || o.vitals().isSpectator() || !o.boundingBox().intersects(box)) continue;
            double dx = target.x() - o.x(), dy = target.y() - o.y(), dz = target.z() - o.z();
            if (dx * dx + dy * dy + dz * dz > 3.5 * 3.5) continue;
            push(o, o.x() - target.x(), o.y() - target.y(), o.z() - target.z(), heavy, HoglinBase.knockbackResistance(o));
        }
    }

    /** 살아 있는 몹 쪽 대상 조건: 대상 자신 아님·같은 팀 아님·맞은 대상이 주인인 길들인 동물 아님·표식 거치대 아님·거리 ≤ 3.5. */
    private static boolean eligible(Targetable p, Targetable target, LivingEntity e) {
        if (e == p || e == target || p.isAlliedTo(e)) return false;
        // 1.21.8: 맞은 대상이 주인인 길들인 동물을 뺀다(때린 쪽이 주인인 동물은 같은 팀으로 이미 걸러진다)
        if (e instanceof TamableAnimal t && t.isTame()
                && (target instanceof Player tp ? tp.uuid() : ((Entity) target).uuid()).equals(t.getOwnerUUID())) return false;
        if (e instanceof ArmorStand as && as.isMarker()) return false;
        double dx = target.x() - e.x(), dy = target.y() - e.y(), dz = target.z() - e.z();
        return dx * dx + dy * dy + dz * dz <= 3.5 * 3.5;
    }

    /** 힘 = (3.5 - 거리) × 0.7F × (낙하 > 5 이면 2배) × (1 - 넉백 저항). 양수면 (방향×힘).x, 0.7F, .z 만큼 민다. */
    private static void push(Targetable t, double dx, double dy, double dz, boolean heavy, double resistance) {
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double power = (3.5 - len) * (double) 0.7F * (heavy ? 2 : 1) * (1.0 - resistance);
        if (!(power > 0.0)) return;
        double nx = 0.0, nz = 0.0;
        if (len >= 1.0E-5) { nx = dx / len * power; nz = dz / len * power; }   // Vec3.normalize().scale(power)
        if (t instanceof Player pl) pl.pushAndSendNow(nx, (double) 0.7F, nz);   // ServerPlayer 는 push 뒤 속도 패킷을 바로 보낸다
        else t.addDeltaMovement(nx, (double) 0.7F, nz);
    }
}
