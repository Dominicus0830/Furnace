// 플레이어 근접 공격(바닐라 Player.attack): 쿨다운 배율·치명타·질주 넉백·휘두르기 쓸기·공격 인챈트·불 붙이기. 대상은 몹·플레이어 둘 다.
// 쓸기(sweep_attack)·피해 표시(damage_indicator)는 level_particles 로, 치명타(crit)·마법 치명타는 animate 로 보낸다.
// 공격력·공격 속도·이동 속도는 PlayerAttributes(힘·나약함·성급함·피로 포함)로 계산하고, 마법 부여는 Enchants·EnchantEffects 가 맡는다.
// 쓸기는 같은 팀(isAlliedTo)을 건너뛴다.
// 생물이 아닌 엔티티(보트·수레·액자·수정)와 엔더 드래곤 파트도 같은 경로를 탄다(바닐라 Player.attack 은 대상 종류를 가리지 않는다):
// 쿨다운·힘/나약함·마법 부여·소리·밀치기는 똑같이 적용하고, 치명타·불 붙이기·무기 내구도·피해 표시·통계는 대상이 LivingEntity 일 때만이다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.item.ItemTools;

public final class PlayerMelee {
    private PlayerMelee() {}

    /** 공격 결과 — 무기 내구도(hurtEnemy)는 손 사본을 가진 region 이 깎는다. */
    public record Result(boolean hurt, int weaponDamage) {
        static final Result MISS = new Result(false, 0);
    }

    /** 쓸기 대상을 찾는 곳: 엔티티(몹)와 플레이어(엔티티가 아니다). */
    public interface World {
        ChunkLevel level();
        Iterable<Player> players();
    }

    /**
     * 생물이 아닌 엔티티를 Player.attack 에 태우는 어댑터(Entity 는 Targetable 이 아니다). 생물 전용 단계는 {@link #isLiving} 이 막고,
     * 피해(hurtBy)·밀기(push)·불 붙이기·종류 태그 조회만 엔티티로 넘긴다.
     */
    public record Raw(Entity entity) implements Targetable {
        @Override public int id() { return entity.id(); }
        @Override public double x() { return entity.x(); }
        @Override public double y() { return entity.y(); }
        @Override public double z() { return entity.z(); }
        @Override public double eyeY() { return entity.eyeY(); }
        @Override public float bbWidth() { return entity.bbWidth(); }
        @Override public float bbHeight() { return entity.bbHeight(); }
        @Override public AABB boundingBox() { return entity.boundingBox(); }
        @Override public org.domi.furnace.server.block.Pos blockPosition() { return entity.blockPosition(); }
        @Override public boolean isAlive() { return entity.isAlive(); }
        @Override public boolean canBeSeenAsEnemy() { return false; }
        @Override public boolean canBeSeenByAnyone() { return false; }   // LivingEntity 가 아니라 대상 조건에 들 수 없다
        @Override public double visibilityPercent(Entity looker) { return 1.0; }
        @Override public boolean isPlayer() { return false; }
        @Override public boolean hurtByMob(Entity.Damage source, float amount, Mob attacker) { return entity.hurt(source, amount); }
        @Override public void addDeltaMovement(double dx, double dy, double dz) { entity.push(dx, dy, dz); }
        @Override public void pushBy(double dx, double dy, double dz, Rider pusher) { entity.pushBy(dx, dy, dz, pusher); }
        @Override public void knockback(double strength, double dx, double dz) {}
        @Override public org.domi.furnace.api.text.Text displayName() { return entity.displayName(); }
    }

    /** 대상이 엔티티면 그 엔티티(생물이 아닌 것은 어댑터 안의 것), 플레이어·드래곤 파트면 null. 종류 태그·불 붙이기에 쓴다. */
    private static Entity entityOf(Targetable t) {
        if (t instanceof Raw r) return r.entity();
        return t instanceof Entity e ? e : null;
    }

    /** getDamageBonus(무기, 대상의 MobType). 생물이 아니면 종류 없음(날카로움만). */
    static float enchantDamageBonus(ItemStack weapon, Targetable target) {
        return Enchants.damageBonus(weapon, entityOf(target) instanceof LivingEntity le ? le.getMobType() : MobType.UNDEFINED);
    }

    /** hurtEnemy 내구 감소: 검·삼지창 1, 도끼·곡괭이·삽·괭이 2, 그 밖 0. */
    static int weaponDurabilityCost(ItemStack weapon) {
        if (weapon.isEmpty()) return 0;
        String n = ItemTools.itemName(weapon);
        if (n.endsWith("_sword") || n.equals("minecraft:trident")) return 1;
        if (n.endsWith("_axe") || n.endsWith("_pickaxe") || n.endsWith("_shovel") || n.endsWith("_hoe")) return 2;
        return 0;
    }

    private static float healthOf(Targetable t) {
        if (t instanceof LivingEntity le) return le.health();
        if (t instanceof Player p) return p.vitals().health();
        return 0.0F;
    }

    private static boolean isLiving(Targetable t) { return t instanceof LivingEntity || t instanceof Player; }

    private static final org.domi.furnace.server.entity.damage.DamageContext.Extras SWEEP = org.domi.furnace.server.entity.damage.DamageContext.Extras.flags(org.domi.furnace.server.entity.damage.DamageContext.SWEEP);

    /**
     * Paper Player.attack 의 튕길 수 있는 투사체 갈래: 마법 부여 추가 피해 × 공격 세기(0.5)로 생물 아닌 엔티티 피해 이벤트를 불러 취소면 true.
     */
    public static boolean deflectDamageCancelled(Player p, Entity target) {
        ItemStack weapon = p.inventory().get(p.inventory().heldWindowSlot());
        float f = (float) PlayerAttributes.value(p, org.domi.furnace.server.attribute.Attribute.ATTACK_DAMAGE);
        float g = enchantDamageBonus(weapon, new Raw(target));
        g *= p.attackStrengthScale(0.5F);
        ChunkLevel level = target.level();
        if (level == null || !Float.isNaN(level.gameEvents().nonLivingDamage(target, "player_attack", g, p, p, false))) return false;
        target.lastDamageCancelled = true;
        return true;
    }

    /** Player.attack(target). 주 손 무기는 p.inventory() 의 들고 있는 칸. */
    public static Result attack(World w, Player p, Targetable target) {
        ChunkLevel level = w.level();
        ItemStack weapon = p.inventory().get(p.inventory().heldWindowSlot());
        float f = (float) PlayerAttributes.value(p, org.domi.furnace.server.attribute.Attribute.ATTACK_DAMAGE);
        float g = enchantDamageBonus(weapon, target);
        float h = p.attackStrengthScale(0.5F);
        f *= 0.2F + h * h * 0.8F;
        g *= h;
        // 공격 쿨다운 초기화: Paper 는 Player.attack 에서 하지 않고 피해가 들어갈 때(LivingEntity.actuallyHurt) 한다 — 휘두르기 패킷도 초기화한다
        if (!(f > 0.0F || g > 0.0F)) return Result.MISS;
        boolean strong = h > 0.9F;
        boolean sprintHit = p.sprinting() && strong;
        int knockback = Enchants.level("minecraft:knockback", p);
        if (sprintHit) {
            sound(level, p, "minecraft:entity.player.attack.knockback");
            knockback++;
        }
        boolean crit = strong && p.vitals().fallDistance() > 0.0F && !p.onGround() && !p.onClimbable && !p.wasTouchingWater
                && !p.vitals().hasEffect(MobEffect.BLINDNESS) && p.vehicle() == null && isLiving(target) && !p.sprinting();
        float critical = level != null && isLiving(target) ? level.gameEvents().criticalHit(p, target, crit) : crit ? 1.5F : Float.NaN;
        crit = !Float.isNaN(critical);   // 플러그인 PlayerCriticalHitEvent 가 켜고 끌 수 있다
        if (crit) f *= critical;
        float total = f + g;
        // walkDist - walkDistO: 이번 틱 수평 이동 × 0.6 (마지막 이동 패킷의 변위로 본다) < getSpeed(0.1)
        double[] mv = p.knownMovement();
        double walked = Math.sqrt(mv[0] * mv[0] + mv[2] * mv[2]) * 0.6;
        float speed = (float) PlayerAttributes.value(p, org.domi.furnace.server.attribute.Attribute.MOVEMENT_SPEED);   // getSpeed()
        boolean sweep = strong && !crit && !sprintHit && p.onGround() && walked < speed && ItemTools.itemName(weapon).endsWith("_sword");
        float before = healthOf(target);
        int fire = Enchants.level("minecraft:fire_aspect", p);
        boolean preIgnited = fire > 0 && isLiving(target) && !onFire(target) && ignite(level, p, target, 1.0F);   // 불에 탄 채 죽게 먼저 1초
        double[] victimBefore = target instanceof Player v0 ? v0.saveVelocityForMelee() : null;   // 맞기 전 속도(바닐라 cmx.e: 보낸 뒤 되돌린다)
        // Paper: 치명타면 damageSource.critical(true)(플러그인 EntityDamageByEntityEvent.isCritical)
        boolean hurt = crit ? org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.flags(org.domi.furnace.server.entity.damage.DamageContext.CRITICAL), () -> hurt(level, p, target, total))
                : hurt(level, p, target, total);
        if (!hurt) {
            sound(level, p, "minecraft:entity.player.attack.nodamage");
            if (preIgnited) clearFire(target);
            return Result.MISS;
        }
        float yr = p.yaw() * (float) (Math.PI / 180.0);
        float sin = org.domi.furnace.server.block.Dir.sin(yr), cos = org.domi.furnace.server.block.Dir.cos(yr);
        if (knockback > 0) {
            if (isLiving(target)) target.knockback(knockback * 0.5F, sin, -cos, p, "ENTITY_ATTACK");
            else target.pushBy(-sin * knockback * 0.5F, 0.1, cos * knockback * 0.5F, p);   // push
            p.scaleVelocityAfterAttack();   // 바닐라: 때린 쪽 속도 × (0.6, 1, 0.6)
            p.sprinting(false);
        }
        if (sweep) {
            float swept = 1.0F + Enchants.sweepingDamageRatio(p) * total;
            AABB box = target.boundingBox().inflate(1.0, 0.25, 1.0);
            // Paper: playerAttack(p).sweep() 로 먼저 때리고, 들어갔을 때만 민다
            for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, box, e -> true)) {
                if (le == target || p.isAlliedTo(le) || (le instanceof ArmorStand as && as.isMarker()) || distSqr(p, le) >= 9.0) continue;
                if (org.domi.furnace.server.entity.damage.DamageContext.run(SWEEP, () -> hurt(level, p, le, swept))) le.knockback(0.4F, sin, -cos, p, "SWEEP_ATTACK");
            }
            for (Player o : w.players()) {
                if (o == p || o == target || p.isAlliedTo(o) || !o.isAlive() || !o.boundingBox().intersects(box) || distSqr(p, o) >= 9.0) continue;
                if (org.domi.furnace.server.entity.damage.DamageContext.run(SWEEP, () -> hurt(level, p, o, swept))) o.knockback(0.4F, sin, -cos, p, "SWEEP_ATTACK");
            }
            sound(level, p, "minecraft:entity.player.attack.sweep");
            if (level != null) {   // Player.sweepAttack
                double sx = -org.domi.furnace.server.block.Dir.sin(yr), sz = org.domi.furnace.server.block.Dir.cos(yr);
                level.sendParticles(org.domi.furnace.server.net.protocol.play.ParticleOptions.simple("sweep_attack"),
                        p.x() + sx, p.y() + p.bbHeight() * 0.5, p.z() + sz, 0, sx, 0.0, sz, 0.0);
            }
        }
        // 바닐라: 맞은 쪽이 ServerPlayer 이고 hurtMarked 면 틱 끝을 기다리지 않고 속도 패킷을 바로 보낸다
        if (target instanceof Player victim) victim.sendNowAndRevert(victimBefore);
        if (crit) {
            sound(level, p, "minecraft:entity.player.attack.crit");
            animate(p, target, 4);   // crit
        }
        if (!crit && !sweep) sound(level, p, strong ? "minecraft:entity.player.attack.strong" : "minecraft:entity.player.attack.weak");
        if (g > 0.0F) animate(p, target, 5);   // magicCrit
        p.setLastHurtMob(target instanceof Raw ? null : target);   // 바닐라 LivingEntity.setLastHurtMob: LivingEntity 가 아니면 null
        EnchantEffects.doPostHurt(level, target, p);
        EnchantEffects.doPostDamage(p, target);
        // 맞힌 것이 EnderDragonPart 면 hurtEnemy 는 부모 드래곤(LivingEntity) 기준이다. 공격 뒤 마법 부여 효과만 맞힌 파트 자신에게 간다.
        Targetable entity = target instanceof EnderDragonPart part ? part.parent : target;
        int cost = isLiving(entity) ? weaponDurabilityCost(weapon) : 0;   // hurtEnemy
        var enchantHooks = org.domi.furnace.server.block.EnchantmentHooks.get();   // 플러그인 마법부여 효과
        if (enchantHooks != null && isLiving(entity)) enchantHooks.attack(p, target, weapon);
        var itemHooks = org.domi.furnace.server.block.ItemBehaviorHooks.get();   // 플러그인 아이템 동작의 hurtEnemy
        if (itemHooks != null && isLiving(entity)) itemHooks.hurtEnemy(p, entity, weapon);
        float dealt = before - healthOf(target);   // 바닐라 순서: 통계 → 불 → 피해 표시
        if (isLiving(target)) {
            p.awardStat("minecraft:damage_dealt", Math.round(dealt * 10.0F));
            if (fire > 0) ignite(level, p, target, 4.0F * fire);
        }
        if (level != null && isLiving(target) && dealt > 2.0F) {   // damage_indicator: 입힌 양 × 0.5 개
            level.sendParticles(org.domi.furnace.server.net.protocol.play.ParticleOptions.simple("damage_indicator"),
                    target.x(), target.y() + target.bbHeight() * 0.5, target.z(), (int) (dealt * 0.5), 0.1, 0.0, 0.1, 0.2);
        }
        p.vitals().causeFoodExhaustion(0.1F, org.domi.furnace.api.event.player.PlayerExhaustionEvent.Reason.ATTACK);
        return new Result(true, cost);
    }

    /** target.hurt(playerAttack(p), amount). */
    static boolean hurt(ChunkLevel level, Player p, Targetable target, float amount) {
        var dmg = Entity.Damage.playerAttack(p);
        if (target instanceof LivingEntity le) return le.hurtBy(dmg, amount, p);
        if (target instanceof Player victim) {
            victim.shieldLevel = level;
            return victim.vitals().hurt(DamageType.PLAYER_ATTACK, amount, p);
        }
        if (target instanceof Raw r) return r.entity().hurtBy(dmg, amount, p);
        if (target instanceof EnderDragonPart part) return part.hurt(dmg, amount, p);
        return target.hurtByMob(dmg, amount, null);
    }

    /** 불 붙이기(Paper EntityCombustByEntityEvent 를 거친다). 붙였으면 true — 플레이어·몹 공통. */
    static boolean ignite(ChunkLevel level, Rider attacker, Targetable target, float seconds) {
        Entity e = entityOf(target);
        return Combust.byEntity(level, e != null ? (Object) e : target, attacker, seconds);
    }

    private static boolean onFire(Targetable t) { return t instanceof Player p ? p.isOnFire() : entityOf(t) instanceof Entity e && e.isOnFire(); }

    private static void clearFire(Targetable t) {
        if (t instanceof Player p) p.runOnOwner(p::clearFire);
        else if (entityOf(t) instanceof Entity e) e.clearFire();
    }

    private static double distSqr(Player p, Targetable t) {
        double dx = p.x() - t.x(), dy = p.y() - t.y(), dz = p.z() - t.z();
        return dx * dx + dy * dy + dz * dz;
    }

    /** level.playSound(null, 플레이어 위치, 소리, PLAYERS, 1, 1). */
    private static void sound(ChunkLevel level, Player p, String s) {
        if (level != null) level.playSound(null, p.x(), p.y(), p.z(), s, "players", 1.0F, 1.0F);
    }

    /** crit/magicCrit: ServerChunkCache.broadcastAndSend(때린 쪽, animate(대상, 4·5)). */
    private static void animate(Player p, Targetable target, int action) {
        var pkt = new org.domi.furnace.server.net.protocol.play.Animate(target.id(), action);
        p.send(pkt);
        p.vitals().broadcastToTrackers(pkt);
    }
}
