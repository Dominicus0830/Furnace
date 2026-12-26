// 바닐라 ThrownPotion(투척/지속 물약 공통): 맞으면 반경 4×2×4 안 생물에게 효과(거리 비례), 물이면 불·양초·모닥불과 불붙은 몹을 끄고 물 감응 몹을 다치게 한다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.item.PotionItems;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.AbstractCandleBlock;
import org.domi.furnace.server.block.types.CampfireBlock;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.effect.Potions;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.ThrownPotion")
public class ThrownPotion extends ThrowableProjectile {

    public ThrownPotion(ChunkLevel level, int id) { super(EntityType.POTION, level, id); }

    @Override protected String defaultItem() { return "minecraft:splash_potion"; }

    @Override protected double defaultGravity() { return 0.05F; }

    /** onHitBlock: 물 물약이면 맞은 칸 바깥쪽(면 맞은편 포함)과 그 수평 네 칸의 불을 끈다. 터뜨림은 onHit(바닐라 순서). */
    @Override
    protected void onHitBlock(Hit hit) {
        super.onHitBlock(hit);
        if (hit.blockPos() != null && isWater(getItem())) {
            Pos front = hit.blockPos().relative(hit.face());
            dowseFire(front);
            dowseFire(front.relative(Dir.opposite(hit.face())));
            for (int d : Dir.HORIZONTAL) dowseFire(front.relative(d));
        }
    }

    /** ThrownPotion.dowseFire: 불 태그면 지우고, 켜진 양초면 끄고, 켜진 모닥불이면 소리(1009)·dowse·꺼짐. */
    private void dowseFire(Pos pos) {
        int s = level.getBlockState(pos);
        // Paper EntityChangeBlockEvent: 불이면 공기로(유체 상태의 블록), 양초·모닥불은 꺼진 상태로 — 취소면 그대로
        if (B.isTag(s, "minecraft:fire")) {
            if (B.entityChange(level, this, pos, org.domi.furnace.server.world.StateIds.AIR)) level.removeBlock(pos, false);
        } else if (AbstractCandleBlock.isLit(s)) {
            if (B.entityChange(level, this, pos, CampfireBlock.withoutLit(s))) AbstractCandleBlock.extinguish(null, s, level, pos);
        } else if (CampfireBlock.isLitCampfire(s) && B.entityChange(level, this, pos, CampfireBlock.withoutLit(s))) {
            level.levelEvent(null, 1009, pos, 0);
            CampfireBlock.dowse(getOwner() instanceof BlockActor a ? a : null, level, pos, s);
            level.setBlockAndUpdate(pos, CampfireBlock.withoutLit(s));
        }
    }

    /** 물인가: 물약이 물이고 효과가 하나도 없다. */
    static boolean isWater(ItemStack s) { return PotionItems.potion(s).equals("minecraft:water") && PotionItems.effects(s).isEmpty(); }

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
        java.util.List<MobEffectInstance> effects = PotionItems.effects(stack);
        boolean shown;
        if (isWater(stack)) shown = applyWater(hit);
        else if (stack.itemId() == org.domi.furnace.server.item.ItemContext.id("minecraft:item", "lingering_potion")) shown = makeCloud(stack, hit);
        else shown = applySplash(effects, hit);
        if (shown) {
            int color = PotionItems.color(stack);
            boolean instant = Potions.effectsOf(PotionItems.potion(stack)).stream().anyMatch(e -> e.effect().isInstantaneous());   // Potion.hasInstantEffects: 사용자 지정 효과는 보지 않는다
            level.levelEvent(null, instant ? 2007 : 2002, blockPosition(), color);
        }
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
    }

    /**
     * makeAreaOfEffectCloud: 반경 3, 사용마다 -0.5, 대기 10틱, 틱마다 -반경/지속. 구름은 물약 내용물(물약 + 사용자 지정 효과·색)을 그대로 받고 기본 물약 효과의 1/4 지속은 구름이 센다.
     * Paper: 효과가 없는 물약의 구름은 플러그인이 허락하거나 효과를 넣어야 월드에 들어간다. 돌려주는 값은 취소되지 않았는가.
     */
    private boolean makeCloud(ItemStack stack, Hit hit) {
        AreaEffectCloud cloud = new AreaEffectCloud(level, level.nextEntityId());
        cloud.moveTo(x(), y(), z(), 0.0F, 0.0F);
        Targetable owner = getOwner();
        if (owner instanceof LivingEntity || owner instanceof Player) cloud.setOwner(owner);
        cloud.setRadius(3.0F);
        cloud.setRadiusOnUse(-0.5F);
        cloud.setWaitTime(10);
        cloud.setRadiusPerTick(-cloud.getRadius() / cloud.durationTicks());
        String potion = PotionItems.potion(stack);
        cloud.setPotionContents(potion.equals(PotionItems.EMPTY) ? null : potion, PotionItems.customEffects(stack.tag().nbt()),
                stack.tag().contains("CustomPotionColor", 99) ? (Integer) stack.tag().getInt("CustomPotionColor") : null);
        boolean noEffects = PotionItems.effects(stack).isEmpty();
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
            if (r instanceof Player p) p.runOnOwner(() -> PlayerFire.extinguish(p, p.currentLevel));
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

    /** applySplash: 상자 안 살아 있는 것(isAffectedByPotions, 4칸 안)마다 세기 1 − 거리/4, 직접 맞았으면 1. */
    private boolean applySplash(java.util.List<MobEffectInstance> effects, Hit hit) {
        AABB box = boundingBox().inflate(4.0, 2.0, 4.0);
        Targetable direct = hit != null && hit.isEntity() ? hit.target() : null;
        java.util.Map<Rider, Double> affected = new java.util.LinkedHashMap<>();
        for (Entity e : level.getEntitiesOfType(LivingEntity.class, box, x -> ((LivingEntity) x).isAffectedByPotions())) {
            double d = distSqr(e.x(), e.y(), e.z());
            if (d < 16.0) affected.put(e, e == direct ? 1.0 : 1.0 - Math.sqrt(d) / 4.0);
        }
        level.forEachPlayerIn(box, p -> {
            double d = distSqr(p.x(), p.y(), p.z());
            if (d < 16.0 && p.vitals().health() > 0.0F) affected.put(p, p == direct ? 1.0 : 1.0 - Math.sqrt(d) / 4.0);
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
                int dur = mi.duration() == MobEffectInstance.INFINITE_DURATION ? mi.duration() : (int) (proximity * mi.duration() + 0.5);
                MobEffectInstance n = new MobEffectInstance(mi.effect(), dur, mi.amplifier(), mi.ambient(), mi.visible());   // 아이콘 표시는 입자 표시를 따른다
                if (n.endsWithin(20)) continue;
                if (r instanceof Player p) p.vitals().addEffect(n, effectSource(), org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.POTION_SPLASH);
                else ((LivingEntity) r).addEffect(n, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.POTION_SPLASH);
            }
        });
        return true;
    }

    /** 바닐라 applyInstantenousEffect(직접, 주인, 대상, 단계, 세기): 즉시 피해는 indirectMagic(직접, 주인) 으로 때린다(엔더맨은 이 직접 원인이 물약이면 순간이동). */
    static void applyInstant(Rider r, MobEffectInstance mi, double proximity, Entity direct, Targetable owner) {
        if (r instanceof Player p) {
            int harm = p.vitals().instantHarmAmount(mi.effect(), mi.amplifier(), proximity);
            if (harm >= 0) p.hurtByVia(INDIRECT_MAGIC, harm, owner, direct);
            else p.vitals().applyInstantaneousEffect(mi.effect(), mi.amplifier(), proximity);
            return;
        }
        LivingEntity le = (LivingEntity) r;
        int harm = mi.effect().instantHarmAmount(le.effectHost(), mi.amplifier(), proximity);
        if (harm >= 0) le.hurtByVia(INDIRECT_MAGIC, harm, owner, direct);
        else mi.effect().applyInstantenousEffect(le.effectHost(), mi.amplifier(), proximity);
    }

    private double distSqr(double px, double py, double pz) { return (px - x()) * (px - x()) + (py - y()) * (py - y()) + (pz - z()) * (pz - z()); }

}
