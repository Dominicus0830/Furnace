// 바닐라 AbstractThrownPotion 과 두 물약(투척 ThrownSplashPotion·지속 ThrownLingeringPotion): 맞으면 반경 4×2×4 안 생물에게 효과(거리 비례), 물이면 불·양초·모닥불과 불붙은 몹을 끄고 물 감응 몹을 다치게 한다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.AbstractCandleBlock;
import org.domi.furnace.server.block.types.CampfireBlock;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.effect.Potions;

@org.domi.furnace.server.VanillaPort({
        "net.minecraft.world.entity.projectile.AbstractThrownPotion",
        "net.minecraft.world.entity.projectile.ThrownSplashPotion",
        "net.minecraft.world.entity.projectile.ThrownLingeringPotion"})
public abstract class ThrownPotion extends ThrowableProjectile {

    protected ThrownPotion(EntityType type, ChunkLevel level, int id) { super(type, level, id); }

    public static final class Splash extends ThrownPotion {
        public Splash(ChunkLevel level, int id) { super(EntityType.SPLASH_POTION, level, id); }

        @Override protected String defaultItem() { return "minecraft:splash_potion"; }
    }

    public static final class Lingering extends ThrownPotion {
        public Lingering(ChunkLevel level, int id) { super(EntityType.LINGERING_POTION, level, id); }

        @Override protected String defaultItem() { return "minecraft:lingering_potion"; }
    }

    /** 던지는 물약 아이템(LingeringPotionItem·SplashPotionItem.createPotion)에 맞는 엔티티. */
    public static ThrownPotion forItem(ChunkLevel level, ItemStack stack) {
        return stack.itemId() == org.domi.furnace.server.item.ItemContext.id("minecraft:item", "minecraft:lingering_potion")
                ? new Lingering(level, level.nextEntityId()) : new Splash(level, level.nextEntityId());
    }

    @Override protected double defaultGravity() { return 0.05; }

    /** onHitBlock: 물 물약이면 맞은 칸 바깥쪽(면 맞은편 포함)과 그 수평 네 칸의 불을 끈다. 터뜨림은 onHit(바닐라 순서). */
    @Override
    protected void onHitBlock(Hit hit) {
        super.onHitBlock(hit);
        if (hit.blockPos() != null && Consuming.isWaterPotion(getItem())) {
            Pos front = hit.blockPos().relative(hit.face());
            dowseFire(front);
            dowseFire(front.relative(Dir.opposite(hit.face())));
            for (int d : Dir.HORIZONTAL) dowseFire(front.relative(d));
        }
    }

    /** ThrownPotion.dowseFire: 불 태그면 지우고, 켜진 양초면 끄고, 켜진 모닥불이면 소리(1009)·dowse·꺼짐. */
    private void dowseFire(Pos pos) {
        int s = level.getBlockState(pos);
        if (B.isTag(s, "minecraft:fire")) {
            level.removeBlock(pos, false);
        } else if (AbstractCandleBlock.isLit(s)) {
            AbstractCandleBlock.extinguish(null, s, level, pos);
        } else if (CampfireBlock.isLitCampfire(s)) {
            level.levelEvent(null, 1009, pos, 0);
            CampfireBlock.dowse(getOwner() instanceof BlockActor a ? a : null, level, pos, s);
            level.setBlockAndUpdate(pos, CampfireBlock.withoutLit(s));
        }
    }

    /** onHit: 부딪힘 처리(블록 불 끄기·projectile_land) 뒤에 터뜨린다. */
    @Override
    protected void onHit(Hit hit) {
        super.onHit(hit);
        splash(hit);
    }

    /** Paper CraftThrownPotion.splash(): 맞은 대상 없이 지금 그 자리에서 터뜨린다(handle.splash(null)). */
    public void splashNow() { splash(null); }

    /** Paper splash(HitResult): 플러그인이 취소하면 깨지는 입자·소리(2002·2007)도 없다. 물약은 늘 사라진다. */
    private void splash(Hit hit) {
        ItemStack stack = getItem();
        java.util.List<MobEffectInstance> effects = Consuming.potionEffects(stack);
        boolean shown;
        if (Consuming.isWaterPotion(stack)) shown = applyWater(hit);
        else if (this instanceof Lingering) shown = makeCloud(stack, hit);
        else shown = applySplash(stack, effects, hit);
        if (shown) {
            int color = Consuming.potionColor(stack);
            boolean instant = org.domi.furnace.server.item.ItemTools.component(stack, "minecraft:potion_contents") instanceof java.util.Map<?, ?> pc
                    && pc.get("potion") instanceof String id && Potions.effectsOf(id).stream().anyMatch(e -> e.effect().isInstantaneous());   // Potion.hasInstantEffects: 사용자 지정 효과는 보지 않는다
            level.levelEvent(null, instant ? 2007 : 2002, blockPosition(), color);
        }
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
    }

    /**
     * makeAreaOfEffectCloud: 반경 3, 사용마다 -0.5, 대기 10틱, 틱마다 -반경/지속. 구름은 물약 내용물(물약 + 사용자 지정 효과·색)과 지속 시간 배율(지속 물약 아이템 0.25)을 받는다.
     * Paper: 효과가 없는 물약의 구름은 플러그인이 허락하거나 효과를 넣어야 월드에 들어간다. 돌려주는 값은 취소되지 않았는가.
     */
    private boolean makeCloud(ItemStack stack, Hit hit) {
        AreaEffectCloud cloud = new AreaEffectCloud(level, level.nextEntityId());
        cloud.moveTo(x(), y(), z(), 0.0F, 0.0F);
        Targetable owner = getOwner();
        if (owner instanceof LivingEntity) cloud.setOwner(owner);
        cloud.setRadius(3.0F);
        cloud.setDuration(600);
        if (org.domi.furnace.server.item.ItemTools.component(stack, "minecraft:potion_duration_scale") instanceof Number n) cloud.setPotionDurationScale(n.floatValue());
        cloud.setRadiusOnUse(-0.5F);
        cloud.setWaitTime(10);
        cloud.setRadiusPerTick(-cloud.getRadius() / cloud.durationTicks());
        java.util.Map<?, ?> pc = org.domi.furnace.server.item.ItemTools.component(stack, "minecraft:potion_contents") instanceof java.util.Map<?, ?> m ? m : java.util.Map.of();
        java.util.List<MobEffectInstance> custom = new java.util.ArrayList<>();
        if (pc.get("custom_effects") instanceof java.util.List<?> ce) for (Object o : ce) if (o instanceof java.util.Map<?, ?> m) custom.add(Consuming.fromMap(m));
        cloud.setPotionContents(pc.get("potion") instanceof String id ? id : null, custom, pc.get("custom_color") instanceof Number n ? n.intValue() : null);
        boolean noEffects = Consuming.potionEffects(stack).isEmpty();
        Boolean allowsEmpty = level.gameEvents().lingeringSplash(this, hit, cloud);
        if (allowsEmpty == null) return false;
        if (!cloud.isRemoved() && (allowsEmpty || !noEffects || !cloud.allEffects().isEmpty())) level.addFreshEntity(cloud);
        return true;
    }

    /** applyWater: 물에 약한 것(4칸 안)은 다치고, 불붙은 것(4칸 안, 플레이어 포함)은 꺼지고, 상자 안 아홀로틀은 물기를 채운다. */
    private boolean applyWater(Hit hit) {
        AABB box = boundingBox().inflate(4.0, 2.0, 4.0);
        java.util.List<Rider> damage = new java.util.ArrayList<>(), rehydrate = new java.util.ArrayList<>(), extinguish = new java.util.ArrayList<>();
        for (Entity e : level.getEntitiesOfType(LivingEntity.class, box, null)) {
            LivingEntity le = (LivingEntity) e;
            if (le instanceof Axolotl) rehydrate.add(le);
            if (distSqr(le.x(), le.y(), le.z()) >= 16.0) continue;
            if (le.isSensitiveToWater()) damage.add(le);
            if (le.isOnFire() && le.isAlive()) extinguish.add(le);
        }
        level.forEachPlayerIn(box, p -> { if (distSqr(p.x(), p.y(), p.z()) < 16.0 && p.isOnFire() && p.isAlive()) extinguish.add(p); });
        var use = level.gameEvents().waterSplash(this, hit, new org.domi.furnace.server.plugin.GameEvents.WaterSplash(damage, rehydrate, extinguish));
        if (use == null) return false;
        Targetable owner = getOwner();
        for (Rider r : use.damage()) {
            if (r instanceof Player p) p.hurtByVia(INDIRECT_MAGIC, 1.0F, owner, this);
            else ((LivingEntity) r).hurtByVia(INDIRECT_MAGIC, 1.0F, owner, this);
        }
        for (Rider r : use.extinguish()) {
            if (r instanceof Player p) p.runOnOwner(() -> PlayerFire.extinguishFire(p, level));
            else ((LivingEntity) r).extinguishFire();
        }
        for (Rider r : use.rehydrate()) if (r instanceof Axolotl a) a.rehydrate();
        return true;
    }

    /** damageSources().indirectMagic(물약이나 구름, 주인). */
    static final Damage INDIRECT_MAGIC = new Damage("indirect_magic", false, false, false);

    /** Paper: 월드 pvp 가 꺼져 있으면 플레이어가 던진 투척 물약의 이 효과들은 다른 플레이어에게 걸리지 않는다. */
    private static final java.util.Set<org.domi.furnace.server.effect.MobEffect> NO_PVP = java.util.Set.of(org.domi.furnace.server.effect.MobEffect.SLOWNESS,
            org.domi.furnace.server.effect.MobEffect.MINING_FATIGUE, org.domi.furnace.server.effect.MobEffect.INSTANT_DAMAGE, org.domi.furnace.server.effect.MobEffect.BLINDNESS,
            org.domi.furnace.server.effect.MobEffect.HUNGER, org.domi.furnace.server.effect.MobEffect.WEAKNESS, org.domi.furnace.server.effect.MobEffect.POISON);

    /**
     * applySplash: 맞은 자리로 옮긴 상자에서 4×2×4 안 살아 있는 것(isAffectedByPotions)마다, 그 상자와 대상 상자(여유만큼 부풀림) 사이 거리가 4 안이면
     * 세기 1 − 거리/4.
     */
    private boolean applySplash(ItemStack stack, java.util.List<MobEffectInstance> effects, Hit hit) {
        AABB at = hit == null ? boundingBox() : boundingBox().move(hit.x() - x(), hit.y() - y(), hit.z() - z());
        AABB box = at.inflate(4.0, 2.0, 4.0);
        double margin = Math.max(0.0F, Math.min(0.3F, (tickCount - 2) / 20.0F));   // ProjectileUtil.computeMargin
        float scale = org.domi.furnace.server.item.ItemTools.component(stack, "minecraft:potion_duration_scale") instanceof Number n ? n.floatValue() : 1.0F;
        java.util.Map<Rider, Double> affected = new java.util.LinkedHashMap<>();
        for (Entity e : level.getEntitiesOfType(LivingEntity.class, box, x -> ((LivingEntity) x).isAffectedByPotions())) {
            double d = boxDistSqr(at, e.boundingBox().inflate(margin, margin, margin));
            if (d < 16.0) affected.put(e, 1.0 - Math.sqrt(d) / 4.0);
        }
        level.forEachPlayerIn(box, p -> {
            double d = boxDistSqr(at, p.boundingBox().inflate(margin, margin, margin));
            if (d < 16.0 && p.vitals().health() > 0.0F) affected.put(p, 1.0 - Math.sqrt(d) / 4.0);
        });
        var use = level.gameEvents().potionSplash(this, hit, affected);
        if (use == null) return false;
        Targetable owner = getOwner();
        boolean pvp = level.pvp();
        use.forEach((r, proximity) -> {
            for (MobEffectInstance mi : effects) {
                if (!pvp && owner instanceof Player && r instanceof Player && r != owner && NO_PVP.contains(mi.effect())) continue;
                if (mi.effect().isInstantaneous()) {
                    applyInstant(r, mi, proximity, this, owner);
                    continue;
                }
                int dur = mi.duration() == MobEffectInstance.INFINITE_DURATION || mi.duration() == 0 ? mi.duration() : (int) (proximity * mi.duration() * scale + 0.5);
                MobEffectInstance n = new MobEffectInstance(mi.effect(), dur, mi.amplifier(), mi.ambient(), mi.visible(), mi.showIcon());
                if (n.endsWithin(20)) continue;
                if (r instanceof Player p) p.vitals().addEffect(n, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.POTION_SPLASH);
                else ((LivingEntity) r).addEffect(n, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.POTION_SPLASH);
            }
        });
        return true;
    }

    /** 바닐라 applyInstantenousEffect(직접, 주인, 대상, 단계, 세기): 즉시 피해는 indirectMagic(직접, 주인) 으로 때린다(엔더맨은 이 직접 원인이 물약이면 순간이동). */
    static void applyInstant(Rider r, MobEffectInstance mi, double proximity, Entity direct, Targetable owner) {
        if (r instanceof Player p) {
            int harm = p.vitals().instantHarmAmount(mi.effect(), mi.amplifier(), proximity);
            if (harm >= 0) { if (p.vitals().effectTickAllowed(mi.effect(), mi.amplifier())) p.hurtByVia(INDIRECT_MAGIC, harm, owner, direct); }
            else p.vitals().applyInstantaneousEffect(mi.effect(), mi.amplifier(), proximity);
            return;
        }
        LivingEntity le = (LivingEntity) r;
        int harm = mi.effect().instantHarmAmount(le.effectHost(), mi.amplifier(), proximity);
        if (harm >= 0) { if (le.effectHost().effectTickAllowed(mi.effect(), mi.amplifier())) le.hurtByVia(INDIRECT_MAGIC, harm, owner, direct); }
        else mi.effect().applyInstantenousEffect(le.effectHost(), mi.amplifier(), proximity);
    }

    /** AABB.distanceToSqr(AABB): 두 상자 사이 가장 가까운 거리의 제곱(겹치면 0). */
    private static double boxDistSqr(AABB a, AABB b) {
        double dx = Math.max(Math.max(a.minX() - b.maxX(), b.minX() - a.maxX()), 0.0);
        double dy = Math.max(Math.max(a.minY() - b.maxY(), b.minY() - a.maxY()), 0.0);
        double dz = Math.max(Math.max(a.minZ() - b.maxZ(), b.minZ() - a.maxZ()), 0.0);
        return dx * dx + dy * dy + dz * dz;
    }

    private double distSqr(double px, double py, double pz) { return (px - x()) * (px - x()) + (py - y()) * (py - y()) + (pz - z()) * (pz - z()); }

    /** 물약은 속도가 아니라 대상 위치 − 물약 위치. */
    @Override
    public double[] hurtKnockbackDirection(Targetable target) { return new double[] {target.x() - x(), target.z() - z()}; }
}
