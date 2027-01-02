// 바닐라 Creeper: 대상이 가까우면 멈춰 부풀어(도화선 30틱) 폭발한다. 부싯돌·화염구로 점화, 떨어지면 도화선이 빨리 탄다.
// 충전된 다른 크리퍼 폭발로 죽은 몹의 머리 떨구기는 canDropMobsSkull/dropSkullIfCharged 로 구현됨.
// Paper: 번개 충전 CreeperPowerEvent, 점화 CreeperIgniteEvent, 터지기 전 ExplosionPrimeEvent(취소면 도화선이 꺼진다), 점화한 엔티티 entityIgniter.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.attribute.AttributeMap;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.entity.ai.goal.*;
import org.domi.furnace.server.item.ItemTags;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.monster.Creeper")
public class Creeper extends Monster {
    public static final int DATA_SWELL_DIR = EntityDataIds.Creeper_DATA_SWELL_DIR, DATA_IS_POWERED = EntityDataIds.Creeper_DATA_IS_POWERED, DATA_IS_IGNITED = EntityDataIds.Creeper_DATA_IS_IGNITED;
    private int oldSwell, swell;
    private int maxSwell = 30;
    private int explosionRadius = 3;
    /** Paper Creeper.entityIgniter: 점화한 엔티티(부싯돌·화염구를 쓴 {@link Player}, 플러그인 ignite(entity) 의 {@link Entity}). 저장하지 않는다. */
    public Object entityIgniter;

    /** 점화한 엔티티의 UUID(없으면 null). */
    public java.util.UUID igniterUuid() {
        return entityIgniter instanceof Entity e ? e.uuid() : entityIgniter instanceof Player p ? p.uuid() : null;
    }

    public Creeper(ChunkLevel level, int id) { super(EntityType.CREEPER, level, id); }

    @Override
    protected void createAttributes(AttributeMap map) {
        super.createAttributes(map);
        map.add(Attribute.MOVEMENT_SPEED, 0.25);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_SWELL_DIR, SetEntityData.SERIALIZER_INT, -1);
        entityData.define(DATA_IS_POWERED, SetEntityData.SERIALIZER_BOOLEAN, false);
        entityData.define(DATA_IS_IGNITED, SetEntityData.SERIALIZER_BOOLEAN, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        goalSelector.addGoal(2, new SwellGoal(this));
        goalSelector.addGoal(3, new AvoidEntityGoal(this, Ocelot.class, 6.0F, 1.0, 1.2));
        goalSelector.addGoal(3, new AvoidEntityGoal(this, Cat.class, 6.0F, 1.0, 1.2));
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, 8.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal(this, Player.class, true));
        targetSelector.addGoal(2, new HurtByTargetGoal(this));
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, Damage source) {
        boolean r = super.causeFallDamage(distance, multiplier, source);
        swell += (int) (distance * 1.5F);
        if (swell > maxSwell - 5) swell = maxSwell - 5;
        return r;
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        super.addAdditionalSaveData(tag);
        if ((Boolean) entityData.get(DATA_IS_POWERED)) tag.putBoolean("powered", true);
        tag.putShort("Fuse", (short) maxSwell);
        tag.putByte("ExplosionRadius", (byte) explosionRadius);
        tag.putBoolean("ignited", isIgnited());
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DATA_IS_POWERED, tag.getBoolean("powered"));
        if (tag.contains("Fuse")) maxSwell = tag.getIntOr0("Fuse");
        if (tag.contains("ExplosionRadius")) explosionRadius = tag.getIntOr0("ExplosionRadius");
        if (tag.getBoolean("ignited")) entityData.set(DATA_IS_IGNITED, true);   // Paper: 읽기는 이벤트 없이
    }

    @Override
    public void tick() {
        if (isAlive()) {
            oldSwell = swell;
            if (isIgnited()) setSwellDir(1);
            int i = getSwellDir();
            if (i > 0 && swell == 0) {
                playSound("entity.creeper.primed", 1.0F, 0.5F);
                gameEvent(org.domi.furnace.server.world.gameevent.GameEvent.PRIME_FUSE);
            }
            swell += i;
            if (swell < 0) swell = 0;
            if (swell >= maxSwell) {
                swell = maxSwell;
                explodeCreeper();
            }
        }
        super.tick();
    }

    @Override
    public void thunderHit(org.domi.furnace.server.block.ChunkLevel level, LightningBolt bolt) {
        super.thunderHit(level, bolt);
        if (!level.gameEvents().creeperPower(this, bolt, org.domi.furnace.api.event.entity.CreeperPowerEvent.PowerCause.LIGHTNING)) return;
        entityData.set(DATA_IS_POWERED, true);
    }

    public boolean isPowered() { return (Boolean) entityData.get(DATA_IS_POWERED); }

    /** Paper Creeper.setPowered: 이벤트 없이 바꾼다(플러그인 이벤트는 부르는 쪽). */
    public void setPowered(boolean powered) { entityData.set(DATA_IS_POWERED, powered); }

    public int maxSwell() { return maxSwell; }

    public void setMaxSwell(int ticks) { maxSwell = ticks; }

    public int swell() { return swell; }

    public void setSwell(int ticks) { swell = ticks; }

    public int explosionRadius() { return explosionRadius; }

    public void setExplosionRadius(int radius) { explosionRadius = radius; }

    @Override
    protected String getHurtSound(Damage source) { return "entity.creeper.hurt"; }

    @Override
    protected String getDeathSound() { return "entity.creeper.death"; }

    @Override
    public boolean interact(Player p, int hand, ItemStack held, org.domi.furnace.server.world.Region region) {
        if (!held.isEmpty() && ItemTags.is(held, "minecraft:creeper_igniters")) {
            String sound = ItemTools.itemName(held).equals("minecraft:fire_charge") ? "item.firecharge.use" : "item.flintandsteel.use";
            level.playSound(null, x(), y(), z(), sound, soundSource(), 1.0F, random.nextFloat() * 0.4F + 0.8F);
            entityIgniter = p;
            ignite();
            if (ItemTools.isDamageable(held)) {
                var inv = p.inventory();
                int ws = hand == 0 ? inv.heldWindowSlot() : 45;
                var actor = new org.domi.furnace.server.block.PlayerActor(p, hand == 0 ? held : ItemStack.EMPTY, hand == 1 ? held : ItemStack.EMPTY, 0);
                org.domi.furnace.server.block.BlockBreaking.hurtAndBreak(level, actor, hand, held, 1);
                if (actor.handChanged(hand)) inv.update(ws, held, actor.itemInHand(hand));
            } else if (!p.vitals().instabuild()) {
                var inv = p.inventory();
                inv.update(hand == 0 ? inv.heldWindowSlot() : 45, held, held.withCount(held.count() - 1));
            }
            return true;
        }
        return super.interact(p, hand, held, region);
    }

    /** 폭발로 죽은 몹이 머리를 떨군 횟수(canDropMobsSkull: 충전 상태이고 아직 0회). 저장하지 않는다. */
    private int droppedSkulls;

    public boolean canDropMobsSkull() { return isPowered() && droppedSkulls < 1; }

    public void increaseDroppedSkulls() { droppedSkulls++; }

    /** 죽인 원인이 충전 크리퍼(자기 자신 제외)면 한 번 소비하고 머리를 떨군다. 각 몹의 dropCustomDeathLoot 가 `super` 뒤에 부른다. */
    static void dropSkullIfCharged(LivingEntity victim, Object attacker, String item) {
        if (attacker == victim || !(attacker instanceof Creeper c) || !c.canDropMobsSkull()) return;
        c.increaseDroppedSkulls();
        victim.spawnAtLocation(new ItemStack(org.domi.furnace.server.item.ItemContext.id("minecraft:item", item), 1));
    }

    @Override
    protected void dropCustomDeathLoot(Damage source, boolean byPlayer) {
        super.dropCustomDeathLoot(source, byPlayer);
        dropSkullIfCharged(this, damageSourceEntity(), "creeper_head");
    }

    /** Creeper.explodeCreeper(Paper): ExplosionPrimeEvent 를 취소하면 도화선(swell)과 점화가 꺼지고, 아니면 정한 세기·불로 터진다. */
    public void explodeCreeper() {
        float f = isPowered() ? 2.0F : 1.0F;
        var prime = level.gameEvents().explosionPrime(this, explosionRadius * f, false);
        if (prime == null) {
            swell = 0;
            entityData.set(DATA_IS_IGNITED, false);
            return;
        }
        dead = true;
        level.explode(this, x(), y(), z(), prime.radius(), prime.fire(), level.destroyType("MOB"));
        spawnLingeringCloud();
        triggerOnDeathMobEffects(RemovalReason.KILLED);
        discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.EXPLODE);
    }

    /** Creeper.spawnLingeringCloud: 걸린 효과가 있으면 반경 2.5 효과 구름을 남긴다(사용마다 -0.5, 대기 10, 지속은 기본의 절반). */
    private void spawnLingeringCloud() {
        var effects = getActiveEffects();
        if (effects.isEmpty() || level.game().bool(org.domi.furnace.server.config.game.GameKeys.NO_CREEPER_CLOUD)) return;
        AreaEffectCloud cloud = new AreaEffectCloud(level, level.nextEntityId());
        cloud.moveTo(x(), y(), z(), 0.0F, 0.0F);
        cloud.setRadius(2.5F);
        cloud.setRadiusOnUse(-0.5F);
        cloud.setWaitTime(10);
        cloud.setDuration(300);
        cloud.setPotionDurationScale(0.25F);
        cloud.setRadiusPerTick(-cloud.getRadius() / cloud.durationTicks());
        var list = new java.util.ArrayList<org.domi.furnace.server.effect.MobEffectInstance>();
        for (var e : effects) list.add(new org.domi.furnace.server.effect.MobEffectInstance(e));
        cloud.setEffects(list);
        level.addFreshEntity(cloud);
    }

    /** PotionContents.getColor(effects): 보이는 효과 색을 (증폭 + 1) 비중으로 평균한다. 보이는 것이 없으면 기본 -13083194. */
    static int effectsColor(java.util.List<org.domi.furnace.server.effect.MobEffectInstance> list) {
        int r = 0, g = 0, b = 0, count = 0;
        for (var e : list) {
            if (!e.visible()) continue;
            int c = e.effect().color(), amp = e.amplifier() + 1;
            r += amp * (c >> 16 & 255);
            g += amp * (c >> 8 & 255);
            b += amp * (c & 255);
            count += amp;
        }
        if (count == 0) return -13083194;
        return 0xFF000000 | r / count << 16 | g / count << 8 | b / count;   // ARGB.color(r, g, b) 는 불투명(1.21.2~)
    }

    /** Creeper.setTarget: 염소는 대상으로 삼지 않는다. */
    @Override
    public boolean setTarget(Targetable t) {
        return !(t instanceof Goat) && super.setTarget(t);
    }

    /** Creeper.doHurtTarget: 때리지 않는다(맞닿으면 부푼다). */
    @Override
    public boolean doHurtTarget(Targetable t) { return true; }

    public int getSwellDir() { return (Integer) entityData.get(DATA_SWELL_DIR); }

    public void setSwellDir(int d) { entityData.set(DATA_SWELL_DIR, d); }

    public boolean isIgnited() { return (Boolean) entityData.get(DATA_IS_IGNITED); }

    public void ignite() { setIgnited(true); }

    /** Paper Creeper.setIgnited: 값이 바뀔 때만 CreeperIgniteEvent 를 내고, 취소가 아니면 처리기가 정한 값으로 둔다. */
    public void setIgnited(boolean ignited) {
        if (isIgnited() == ignited) return;
        Boolean v = level == null ? Boolean.valueOf(ignited) : level.gameEvents().creeperIgnite(this, ignited);
        if (v != null) entityData.set(DATA_IS_IGNITED, v);
    }

    /** Creeper.getMaxFallDistance: 대상이 있으면 체력만큼 더 뛰어내린다. */
    @Override public int getMaxFallDistance() { return !hasTarget() ? 3 : 3 + (int) (health() - 1.0F); }
}
