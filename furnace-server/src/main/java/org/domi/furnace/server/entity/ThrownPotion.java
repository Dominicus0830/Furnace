// 바닐라 ThrownPotion(투척/지속 물약 공통): 맞으면 반경 4×2×4 안 생물에게 효과(거리 비례), 물이면 불·양초·모닥불과 불붙은 몹을 끄고 물 감응 몹을 다치게 한다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.types.AbstractCandleBlock;
import org.domi.furnace.server.block.types.CampfireBlock;
import org.domi.furnace.server.effect.MobEffectInstance;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.projectile.ThrownPotion")
public class ThrownPotion extends ThrowableProjectile {

    public ThrownPotion(ChunkLevel level, int id) { super(EntityType.POTION, level, id); }

    @Override protected String defaultItem() { return "minecraft:splash_potion"; }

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

    /** onHit: 부딪힘 처리(블록 불 끄기·projectile_land) 뒤에 터뜨린다. 직접 맞은 대상은 엔티티 적중일 때만. */
    @Override
    protected void onHit(Hit hit) {
        super.onHit(hit);
        splash(hit.isEntity() ? hit.target() : null);
    }

    /** Paper CraftThrownPotion.splash(): 맞은 대상 없이 지금 그 자리에서 터뜨린다(handle.splash(null)). */
    public void splashNow() { splash(null); }

    private void splash(Targetable direct) {
        ItemStack stack = getItem();
        java.util.List<MobEffectInstance> effects = Consuming.potionEffects(stack);
        if (Consuming.isWaterPotion(stack)) {
            applyWater();
        } else if (!effects.isEmpty()) {
            if (stack.itemId() == org.domi.furnace.server.item.ItemContext.id("minecraft:item", "lingering_potion")) makeCloud(stack);
            else applySplash(effects, direct);
        }
        int color = Consuming.potionColor(stack);
        boolean instant = !effects.isEmpty() && effects.get(0).effect().isInstantaneous();
        level.levelEvent(null, instant ? 2007 : 2002, blockPosition(), color);
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.HIT);
    }

    /** makeAreaOfEffectCloud: 반경 3, 사용마다 -0.5, 대기 10틱, 틱마다 -반경/지속. 구름은 물약 내용물(물약 + 사용자 지정 효과·색)을 그대로 받고 기본 물약 효과의 1/4 지속은 구름이 센다. */
    private void makeCloud(ItemStack stack) {
        AreaEffectCloud cloud = new AreaEffectCloud(level, level.nextEntityId());
        cloud.moveTo(x(), y(), z(), 0.0F, 0.0F);
        Targetable owner = getOwner();
        if (owner instanceof LivingEntity) cloud.setOwner(owner);
        cloud.setRadius(3.0F);
        cloud.setRadiusOnUse(-0.5F);
        cloud.setWaitTime(10);
        cloud.setRadiusPerTick(-cloud.getRadius() / cloud.durationTicks());
        java.util.Map<?, ?> pc = org.domi.furnace.server.item.ItemTools.component(stack, "minecraft:potion_contents") instanceof java.util.Map<?, ?> m ? m : java.util.Map.of();
        java.util.List<MobEffectInstance> custom = new java.util.ArrayList<>();
        if (pc.get("custom_effects") instanceof java.util.List<?> ce) for (Object o : ce) if (o instanceof java.util.Map<?, ?> m) custom.add(Consuming.fromMap(m));
        cloud.setPotionContents(pc.get("potion") instanceof String id ? id : null, custom, pc.get("custom_color") instanceof Number n ? n.intValue() : null);
        level.addFreshEntity(cloud);
    }

    private void applyWater() {
        AABB box = boundingBox().inflate(4.0, 2.0, 4.0);
        for (Entity e : level.getEntities(this, box, x -> x instanceof LivingEntity)) {
            LivingEntity le = (LivingEntity) e;
            double d = (le.x() - x()) * (le.x() - x()) + (le.y() - y()) * (le.y() - y()) + (le.z() - z()) * (le.z() - z());
            if (d < 16.0) {
                if (le.isSensitiveToWater()) le.hurtByVia(new Entity.Damage("indirect_magic", false, false, false), 1.0F, getOwner(), this);   // indirectMagic(potion, owner)
                if (le.isOnFire() && le.isAlive()) le.clearFire();
            }
        }
        for (Entity e : level.getEntities(this, box, x -> x instanceof Axolotl)) ((Axolotl) e).rehydrate();
    }

    private void applySplash(java.util.List<MobEffectInstance> effects, Targetable direct) {
        AABB box = boundingBox().inflate(4.0, 2.0, 4.0);
        for (Entity e : level.getEntities(this, box, x -> x instanceof LivingEntity)) {
            LivingEntity le = (LivingEntity) e;
            apply(le, effects, direct, distSqr(le.x(), le.y(), le.z()));
        }
        java.util.List<Player> players = new java.util.ArrayList<>();
        level.forEachPlayerIn(box, players::add);
        for (Player p : players) {
            double d = distSqr(p.x(), p.y(), p.z());
            if (d >= 16.0) continue;
            double proximity = p == direct ? 1.0 : 1.0 - Math.sqrt(d) / 4.0;
            for (MobEffectInstance mi : effects) {
                if (mi.effect().isInstantaneous()) {
                    p.vitals().applyInstantaneousEffect(mi.effect(), mi.amplifier(), proximity);
                } else {
                    int dur = (int) (proximity * mi.duration() + 0.5);
                    MobEffectInstance n = new MobEffectInstance(mi.effect(), dur, mi.amplifier(), mi.ambient(), mi.visible(), mi.showIcon());
                    if (!n.endsWithin(20)) p.vitals().addEffect(n, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.POTION_SPLASH);
                }
            }
        }
    }

    private double distSqr(double px, double py, double pz) { return (px - x()) * (px - x()) + (py - y()) * (py - y()) + (pz - z()) * (pz - z()); }

    private void apply(LivingEntity le, java.util.List<MobEffectInstance> effects, Targetable direct, double d) {
        if (d >= 16.0) return;
        double proximity = le == direct ? 1.0 : 1.0 - Math.sqrt(d) / 4.0;
        for (MobEffectInstance mi : effects) {
            if (mi.effect().isInstantaneous()) {
                // 바닐라: 즉시 피해는 indirectMagic(물약, 주인) 으로 때린다(엔더맨은 이 직접 원인이 물약이면 순간이동).
                int harm = mi.effect().instantHarmAmount(le.effectHost(), mi.amplifier(), proximity);
                if (harm >= 0) le.hurtByVia(new Entity.Damage("indirect_magic", false, false, false), harm, getOwner(), this);
                else mi.effect().applyInstantenousEffect(le.effectHost(), mi.amplifier(), proximity);
            } else {
                int dur = (int) (proximity * mi.duration() + 0.5);
                MobEffectInstance n = new MobEffectInstance(mi.effect(), dur, mi.amplifier(), mi.ambient(), mi.visible(), mi.showIcon());
                if (!n.endsWithin(20)) le.addEffect(n, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.POTION_SPLASH);
            }
        }
    }

    /** 물약은 속도가 아니라 대상 위치 − 물약 위치. */
    @Override
    public double[] hurtKnockbackDirection(Targetable target) { return new double[] {target.x() - x(), target.z() - z()}; }
}
