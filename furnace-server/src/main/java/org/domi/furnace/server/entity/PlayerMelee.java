// 플레이어 근접 공격(바닐라 Player.attack): 쿨다운 배율·치명타·질주 넉백·휘두르기 쓸기·공격 인챈트·불 붙이기. 대상은 몹·플레이어 둘 다.
// 쓸기(sweep_attack)·피해 표시(damage_indicator)는 level_particles 로, 치명타(crit)·마법 치명타는 animate 로 보낸다.
// 공격력·공격 속도·이동 속도·휘두르기 비율은 PlayerAttributes(힘·나약함·성급함·피로 포함)로 계산하고, 살충은 느림 IV 를 건다.
// 철퇴: 낙하 보너스·밀도(MaceSmash), 관통(CombatRules), 돌풍·가시(EnchantEffects). 쓸기는 같은 팀(isAlliedTo)을 건너뛴다.
// 생물이 아닌 엔티티(보트·수레·액자·수정)와 엔더 드래곤 파트도 같은 경로를 탄다(바닐라 Player.attack 은 대상 종류를 가리지 않는다):
// 쿨다운·힘/나약함·마법 부여·소리·밀치기는 똑같이 적용하고, 치명타·무기 내구도·피해 표시·통계는 대상이 LivingEntity 일 때만이다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.item.ItemTools;

public final class PlayerMelee {
    private PlayerMelee() {}

    /** 공격 결과 — 무기 내구도(postHurtEnemy)는 손 사본을 가진 region 이 깎는다. */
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

    /**
     * getEnchantedDamage(target, base) - base: 날카로움 0.5 × 레벨 + 0.5, 강타(언데드)·살충(절지류)·찌르기(수중 생물) 2.5 × 레벨.
     * 바닐라 EnchantmentHelper.modifyDamage 는 무기의 minecraft:damage 효과를 전부 합치므로 찌르기(삼지창)도 근접에서 같이 더해진다.
     */
    static float enchantDamageBonus(ItemStack weapon, Targetable target) {
        float bonus = 0.0F;
        int sharp = ItemTools.enchantmentLevel(weapon, "minecraft:sharpness");
        if (sharp > 0) bonus += 1.0F + 0.5F * (sharp - 1);
        Entity e = entityOf(target);
        if (e != null) {
            int smite = ItemTools.enchantmentLevel(weapon, "minecraft:smite");
            if (smite > 0 && e.type().is("minecraft:sensitive_to_smite")) bonus += 2.5F * smite;
            int bane = ItemTools.enchantmentLevel(weapon, "minecraft:bane_of_arthropods");
            if (bane > 0 && e.type().is("minecraft:sensitive_to_bane_of_arthropods")) bonus += 2.5F * bane;
            int impaling = ItemTools.enchantmentLevel(weapon, "minecraft:impaling");
            if (impaling > 0 && e.type().is("minecraft:sensitive_to_impaling")) bonus += 2.5F * impaling;
        }
        return bonus;
    }

    /** getKnockback: attack_knockback 속성(주 손 add_value) + 밀치기 레벨. */
    static float knockback(ItemStack weapon) {
        return ItemTools.attributeBonus(weapon, "minecraft:attack_knockback", "mainhand") + ItemTools.enchantmentLevel(weapon, "minecraft:knockback");
    }

    /** sweeping_damage_ratio: 휘두르기 날 레벨 / (레벨 + 1). */
    static float sweepingRatio(ItemStack weapon) {
        int lvl = ItemTools.enchantmentLevel(weapon, "minecraft:sweeping_edge");
        return lvl > 0 ? (float) lvl / (lvl + 1) : 0.0F;
    }

    /** ItemStack.postHurtEnemy 내구 감소: weapon.item_damage_per_attack, 없으면 0. */
    static int weaponDurabilityCost(ItemStack weapon) {
        return ItemTools.component(weapon, "minecraft:weapon") instanceof java.util.Map<?, ?> m
                ? m.get("item_damage_per_attack") instanceof Number n ? n.intValue() : 1 : 0;
    }

    private static float healthOf(Targetable t) {
        if (t instanceof LivingEntity le) return le.health();
        if (t instanceof Player p) return p.vitals().health();
        return 0.0F;
    }

    private static boolean isLiving(Targetable t) { return t instanceof LivingEntity || t instanceof Player; }

    private static final org.domi.furnace.server.entity.damage.DamageContext.Extras SWEEP = org.domi.furnace.server.entity.damage.DamageContext.Extras.flags(org.domi.furnace.server.entity.damage.DamageContext.SWEEP);

    /**
     * Paper Player.attack 의 튕길 수 있는 투사체 갈래: (getEnchantedDamage - 공격력) × 공격 세기(0.5)로 생물 아닌 엔티티 피해 이벤트를 불러 취소면 true.
     */
    public static boolean deflectDamageCancelled(Player p, Entity target) {
        ItemStack weapon = p.inventory().get(p.inventory().heldWindowSlot());
        float f = p.autoSpinAttackTicks > 0 ? p.autoSpinAttackDmg : (float) PlayerAttributes.value(p, org.domi.furnace.server.attribute.Attribute.ATTACK_DAMAGE);
        float g = (f + enchantDamageBonus(weapon, new Raw(target))) - f;
        g *= p.attackStrengthScale(0.5F);
        ChunkLevel level = target.level();
        if (level == null || !Float.isNaN(level.gameEvents().nonLivingDamage(target, MaceSmash.damageType(p, weapon, DamageType.PLAYER_ATTACK).path(), g, p, p, false))) return false;
        target.lastDamageCancelled = true;
        return true;
    }

    /** Player.attack(target). 주 손 무기는 p.inventory() 의 들고 있는 칸. */
    public static Result attack(World w, Player p, Targetable target) {
        ChunkLevel level = w.level();
        ItemStack weapon = p.inventory().get(p.inventory().heldWindowSlot());
        float f = p.autoSpinAttackTicks > 0 ? p.autoSpinAttackDmg : (float) PlayerAttributes.value(p, org.domi.furnace.server.attribute.Attribute.ATTACK_DAMAGE);
        float g = (f + enchantDamageBonus(weapon, target)) - f;   // getEnchantedDamage(target, f, source) - f
        float h = p.attackStrengthScale(0.5F);
        f *= 0.2F + h * h * 0.8F;
        g *= h;
        // 공격 쿨다운 초기화: Paper 는 Player.attack 에서 하지 않고 피해가 들어갈 때(LivingEntity.actuallyHurt) 한다 — 휘두르기 패킷도 초기화한다
        if (!(f > 0.0F || g > 0.0F)) return Result.MISS;
        boolean strong = h > 0.9F;
        boolean sprintHit = p.sprinting() && strong;
        if (sprintHit) sound(level, p, "minecraft:entity.player.attack.knockback");
        f += MaceSmash.attackDamageBonus(p, weapon);   // item.getAttackDamageBonus: 치명타 배율 앞
        boolean crit = strong && p.vitals().fallDistance() > 0.0F && !p.onGround() && !p.onClimbable && !p.wasTouchingWater
                && !p.vitals().hasEffect(MobEffect.BLINDNESS) && p.vehicle() == null && isLiving(target) && !p.sprinting()
                && (level == null || !level.game().bool(org.domi.furnace.server.config.game.GameKeys.NO_CRITS));
        float critical = level != null && isLiving(target) ? level.gameEvents().criticalHit(p, target, crit) : crit ? 1.5F : Float.NaN;
        crit = !Float.isNaN(critical);   // 플러그인 PlayerCriticalHitEvent 가 켜고 끌 수 있다
        if (crit) f *= critical;
        float total = f + g;
        boolean sweep = false;
        if (strong && !crit && !sprintHit && p.onGround()) {
            Vec3 mv = p.getKnownMovement();
            double limit = (float) PlayerAttributes.value(p, org.domi.furnace.server.attribute.Attribute.MOVEMENT_SPEED) * 2.5;   // getSpeed() * 2.5
            sweep = mv.x() * mv.x() + mv.z() * mv.z() < limit * limit && org.domi.furnace.server.item.ItemContext.isInTag("minecraft:item", "minecraft:swords", weapon.itemId());
        }
        float before = healthOf(target);
        double[] victimBefore = target instanceof Player v0 ? v0.saveVelocityForMelee() : null;   // 맞기 전 속도(바닐라 cmx.e: 보낸 뒤 되돌린다)
        // Paper: 치명타면 damageSource.critical(true)(플러그인 EntityDamageByEntityEvent.isCritical)
        boolean hurt = crit ? org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.flags(org.domi.furnace.server.entity.damage.DamageContext.CRITICAL), () -> hurt(level, p, target, total, weapon))
                : hurt(level, p, target, total, weapon);
        if (!hurt) {
            sound(level, p, "minecraft:entity.player.attack.nodamage");
            return Result.MISS;
        }
        float yr = p.yaw() * (float) (Math.PI / 180.0);
        float sin = org.domi.furnace.server.block.Dir.sin(yr), cos = org.domi.furnace.server.block.Dir.cos(yr);
        float k = knockback(weapon) + (sprintHit ? 1.0F : 0.0F);
        if (k > 0.0F) {
            if (isLiving(target)) target.knockback(k * 0.5F, sin, -cos, p, "ENTITY_ATTACK");
            else target.pushBy(-sin * k * 0.5F, 0.1, cos * k * 0.5F, p);   // push
            p.scaleVelocityAfterAttack();   // 바닐라: 때린 쪽 속도 × (0.6, 1, 0.6)
            if (level == null || !level.game().bool(org.domi.furnace.server.config.game.GameKeys.KEEP_SPRINT_ON_ATTACK)) p.sprinting(false);
        }
        // 바닐라: 맞은 쪽이 ServerPlayer 이고 hurtMarked 면 틱 끝을 기다리지 않고 속도 패킷을 바로 보낸다
        if (target instanceof Player victim) victim.sendNowAndRevert(victimBefore);
        if (sweep) {
            float l = 1.0F + (float) PlayerAttributes.value(p, org.domi.furnace.server.attribute.Attribute.SWEEPING_DAMAGE_RATIO) * f;
            AABB box = target.boundingBox().inflate(1.0, 0.25, 1.0);
            for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, box, e -> true)) {
                if (le == target || p.isAlliedTo(le) || (le instanceof ArmorStand as && as.isMarker()) || distSqr(p, le) >= 9.0) continue;
                float m = (l + enchantDamageBonus(weapon, le)) * h;
                // Paper: playerAttack(p).sweep() 로 먼저 때리고, 들어갔을 때만 밀고 공격 뒤 효과(바닐라는 밀기 → 때리기 → 효과, 늘)
                if (org.domi.furnace.server.entity.damage.DamageContext.run(SWEEP, () -> le.hurtBy(Entity.Damage.playerAttack(p).withWeapon(weapon), m, p))) {
                    le.knockback(0.4F, sin, -cos, p, "SWEEP_ATTACK");
                    postAttack(level, p, weapon, le);
                }
            }
            for (Player o : w.players()) {
                if (o == p || o == target || p.isAlliedTo(o) || !o.isAlive() || !o.boundingBox().intersects(box) || distSqr(p, o) >= 9.0) continue;
                float m = (l + enchantDamageBonus(weapon, o)) * h;
                if (org.domi.furnace.server.entity.damage.DamageContext.run(SWEEP, () -> hurt(level, p, o, m, weapon))) {
                    o.knockback(0.4F, sin, -cos, p, "SWEEP_ATTACK");
                    postAttack(level, p, weapon, o);
                }
            }
            sound(level, p, "minecraft:entity.player.attack.sweep");
            if (level != null) {   // Player.sweepAttack
                double sx = -org.domi.furnace.server.block.Dir.sin(yr), sz = org.domi.furnace.server.block.Dir.cos(yr);
                level.sendParticles(org.domi.furnace.server.net.protocol.play.ParticleOptions.simple("sweep_attack"),
                        p.x() + sx, p.y() + p.bbHeight() * 0.5, p.z() + sz, 0, sx, 0.0, sz, 0.0);
            }
        }
        if (crit) {
            sound(level, p, "minecraft:entity.player.attack.crit");
            animate(p, target, 4);   // crit
        }
        if (!crit && !sweep) sound(level, p, strong ? "minecraft:entity.player.attack.strong" : "minecraft:entity.player.attack.weak");
        if (g > 0.0F) animate(p, target, 5);   // magicCrit
        p.setLastHurtMob(target instanceof Raw ? null : target);   // 바닐라 LivingEntity.setLastHurtMob: LivingEntity 가 아니면 null
        // 바닐라 cmx.e 1048~1065: 맞힌 것이 EnderDragonPart 면 이어지는 hurtEnemy·postHurtEnemy·철퇴 낙하 초기화는 부모 드래곤(LivingEntity) 기준이다.
        // 공격 후 효과(doPostAttackEffects)만 맞힌 파트 자신(target)에게 간다.
        Targetable entity = target instanceof EnderDragonPart part ? part.parent : target;
        int cost = isLiving(entity) ? weaponDurabilityCost(weapon) : 0;   // hurtEnemy → postHurtEnemy
        if (isLiving(entity)) MaceSmash.hurtEnemy(w, p, weapon, entity);   // Item.hurtEnemy → 철퇴 스매시
        if (isLiving(entity) && ItemTools.component(weapon, "minecraft:weapon") != null) p.awardStat("minecraft:used:" + ItemTools.itemName(weapon), 1);   // ItemStack.hurtEnemy: 무기는 쓴 횟수에 센다
        var enchantHooks = org.domi.furnace.server.block.EnchantmentHooks.get();   // 플러그인 마법부여 효과
        if (enchantHooks != null && isLiving(entity)) enchantHooks.attack(p, target, weapon);
        var itemHooks = org.domi.furnace.server.block.ItemBehaviorHooks.get();   // 플러그인 아이템 동작의 hurtEnemy
        if (itemHooks != null && isLiving(entity)) itemHooks.hurtEnemy(p, entity, weapon);
        postAttack(level, p, weapon, target);
        if (isLiving(entity) && MaceSmash.isMace(weapon) && MaceSmash.canSmash(p)) p.vitals().resetFallDistance();   // Mace.postHurtEnemy
        float dealt = before - healthOf(target);   // 바닐라 순서: setLastHurtMob → 공격 후 효과 → 피해 표시 → 통계
        if (level != null && isLiving(target) && dealt > 2.0F) {   // damage_indicator: 입힌 양 × 0.5 개
            level.sendParticles(org.domi.furnace.server.net.protocol.play.ParticleOptions.simple("damage_indicator"),
                    target.x(), target.y() + target.bbHeight() * 0.5, target.z(), (int) (dealt * 0.5), 0.1, 0.0, 0.1, 0.2);
        }
        if (isLiving(target)) p.awardStat("minecraft:damage_dealt", Math.round((before - healthOf(target)) * 10.0F));
        p.vitals().combatExhaustion();
        return new Result(true, cost);
    }

    /** target.hurt(playerAttack(p), amount). 플레이어 대상은 바닐라 LivingEntity.hurt 의 0.4 넉백까지(그쪽 피해 경로엔 넉백이 없다). */
    static boolean hurt(ChunkLevel level, Player p, Targetable target, float amount, ItemStack weapon) {
        DamageType type = MaceSmash.damageType(p, weapon, DamageType.PLAYER_ATTACK);   // Item.getDamageSource: 철퇴로 내려찍으면 mace_smash
        var dmg = Entity.Damage.of(type).withCreativeSource(p.vitals().instabuild()).withWeapon(weapon);
        if (target instanceof LivingEntity le) return le.hurtBy(dmg, amount, p);
        if (target instanceof Player victim) {
            victim.shieldLevel = level;
            boolean r = victim.vitals().hurt(type, amount, p, victim.shieldSource(type.key(), p, null));
            if (victim.vitals().lastHurtFresh) {
                // 방향이 거의 0 일 때의 보정은 knockback 안에서(엔티티 난수 소비 없음)
                victim.knockback(0.4F, LivingEntity.hideFar(p.x() - victim.x()), LivingEntity.hideFar(p.z() - victim.z()), p, "ENTITY_ATTACK");
            }
            return r;
        }
        if (target instanceof Raw r) return r.entity().hurtBy(dmg, amount, p);
        if (target instanceof EnderDragonPart part) return part.hurt(dmg, amount, p);
        return target.hurtByMob(dmg, amount, null);
    }

    /**
     * doPostAttackEffectsWithItemSource: 먼저 맞은 쪽 장비의 가시, 이어서 무기의 발화(불 붙이기 4초 × 레벨)·돌풍,
     * 살충(절지류에게 느림 IV).
     * 살충: apply_mob_effect — 대상의 난수로 후보 고르기 nextInt(1) → 지속 nextFloat 보간(1.5초 ~ 1.5 + 0.5×(레벨−1)초, 반올림 ×20)
     * → 증폭 nextFloat 보간(3 ~ 3).
     */
    static void postAttack(ChunkLevel level, Player p, ItemStack weapon, Targetable target) {
        if (isLiving(target)) EnchantEffects.thorns(level, target, p);
        igniteByWeapon(level, p, target, weapon);
        EnchantEffects.windBurst(level, p, weapon);
        baneSlowness(target, weapon);
    }

    /** 무기의 발화(불 붙이기 4초 × 레벨) — 플레이어·몹 공통(바닐라 minecraft:ignite 는 어떤 엔티티에든, 보트·수레 포함). */
    static void igniteByWeapon(ChunkLevel level, Rider attacker, Targetable target, ItemStack weapon) {
        int fire = ItemTools.enchantmentLevel(weapon, "minecraft:fire_aspect");
        if (fire <= 0) return;
        // Paper Ignite: 주인이 있으면 EntityCombustByEntityEvent(주인, 대상)
        Entity victim = entityOf(target);
        Combust.byEntity(level, victim != null ? (Object) victim : target, attacker, 4.0F * fire);
    }

    /** 살충: 절지류에게 느림 IV — 플레이어·몹 공통. */
    static void baneSlowness(Targetable target, ItemStack weapon) {
        int bane = ItemTools.enchantmentLevel(weapon, "minecraft:bane_of_arthropods");
        Entity victim = entityOf(target);
        if (bane > 0 && victim instanceof LivingEntity e && e.type().is("minecraft:sensitive_to_bane_of_arthropods")) {
            var rnd = e.random();
            rnd.nextInt(1);
            float max = 1.5F + 0.5F * (bane - 1);
            int duration = Math.round((rnd.nextFloat() * (max - 1.5F) + 1.5F) * 20.0F);
            int amp = Math.max(0, Math.round(rnd.nextFloat() * (3.0F - 3.0F) + 3.0F));
            e.addEffect(new org.domi.furnace.server.effect.MobEffectInstance(MobEffect.SLOWNESS, duration, amp), org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.ATTACK);
        }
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
