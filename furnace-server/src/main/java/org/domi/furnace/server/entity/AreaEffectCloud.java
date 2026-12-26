// 바닐라 AreaEffectCloud: 지속 물약·드래곤의 숨결이 남기는 구름. 대기(waitTime) 뒤 5틱마다 반경 안 생물에게 효과를 주고(대상마다 reapplicationDelay),
// 반경이 틱·사용마다 줄고 duration 이 끝나면 사라진다. 효과는 기본 물약(potion, 효과 지속 1/4)과 더한 효과(effects, 그대로) 둘로 가진다.
// 색(COLOR 칸)은 두 효과를 섞은 색이고, 정한 색(fixedColor)이 있으면 그 색이다. 입자는 색과 따로 아무 종류나 가질 수 있다.
package org.domi.furnace.server.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.command.arguments.ParticleArgument;
import org.domi.furnace.server.effect.Potions;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;
import org.domi.furnace.server.net.protocol.play.SetEntityData;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.AreaEffectCloud")
public class AreaEffectCloud extends Entity {

    /** getPistonPushReaction = IGNORE. */
    @Override
    public boolean ignoresPistonPush() { return true; }

    public static final int DATA_RADIUS = EntityDataIds.AreaEffectCloud_DATA_RADIUS, DATA_COLOR = EntityDataIds.AreaEffectCloud_DATA_COLOR, DATA_WAITING = EntityDataIds.AreaEffectCloud_DATA_WAITING, DATA_PARTICLE = EntityDataIds.AreaEffectCloud_DATA_PARTICLE;
    public static final ParticleOptions DRAGON_BREATH_PARTICLE = ParticleOptions.simple("dragon_breath");

    /** 기본 물약 id(없으면 null). */
    private String potion;
    private final List<MobEffectInstance> effects = new ArrayList<>();
    private boolean fixedColor;
    private final Map<Object, Integer> victims = new HashMap<>();
    private int duration = 600, waitTime = 20, reapplicationDelay = 20, durationOnUse;
    private float radiusOnUse, radiusPerTick;
    private Targetable owner;
    private UUID ownerUUID;

    public AreaEffectCloud(ChunkLevel level, int id) {
        super(EntityType.AREA_EFFECT_CLOUD, level, id);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_RADIUS, SetEntityData.SERIALIZER_FLOAT, 3.0F);
        entityData.define(DATA_COLOR, SetEntityData.SERIALIZER_INT, 0);
        entityData.define(DATA_WAITING, SetEntityData.SERIALIZER_BOOLEAN, false);
        entityData.define(DATA_PARTICLE, SetEntityData.SERIALIZER_PARTICLE, ParticleOptions.simple("entity_effect"));
    }

    public float getRadius() { return (Float) entityData.get(DATA_RADIUS); }

    public void setRadius(float r) {
        entityData.set(DATA_RADIUS, Math.max(0.0F, Math.min(32.0F, r)));   // 훅이 크기를 다시 잰다
    }

    /** AreaEffectCloud.onSyncedDataUpdated: 반지름 칸이 바뀌면 refreshDimensions. */
    @Override
    protected void onSyncedDataUpdated(int index) {
        if (index == DATA_RADIUS) refreshDimensions();
        super.onSyncedDataUpdated(index);
    }

    @Override
    public EntityDimensions getDimensions(int pose) { return EntityDimensions.scalable(getRadius() * 2.0F, 0.5F); }

    /** 크기가 바뀌어도 자리는 밀지 않는다. */
    @Override
    protected void refreshDimensions() {
        double px = x(), py = y(), pz = z();
        super.refreshDimensions();
        setPos(px, py, pz);
    }

    /** 더한 효과만 둔다(지속 시간을 줄이지 않는다). */
    public void setEffects(List<MobEffectInstance> list) { setPotionContents(null, list, null); }

    /** 기본 물약·더한 효과·정한 색(null 이면 효과를 섞은 색)을 한꺼번에 둔다. */
    public void setPotionContents(String potionId, List<MobEffectInstance> custom, Integer color) {
        potion = potionId;
        effects.clear();
        effects.addAll(custom);
        fixedColor = color != null;
        if (fixedColor) entityData.set(DATA_COLOR, color);
        else updateColor();
    }

    /** 기본 물약 이름(minecraft:..., 없으면 null). */
    public String potion() { return potion; }

    /** 사용자 지정 효과의 복사본. */
    public List<MobEffectInstance> customEffects() { return new ArrayList<>(effects); }

    /** 사용자 지정 효과만 바꾼다(바닐라 필드처럼 색은 그대로). */
    public void customEffects(List<MobEffectInstance> list) {
        effects.clear();
        effects.addAll(list);
    }

    /** 정한 색(없으면 null). */
    public Integer customColor() { return fixedColor ? (Integer) getColor() : null; }

    public int getColor() { return (Integer) entityData.get(DATA_COLOR); }

    /** 거는 효과: 기본 물약 효과는 지속 시간 1/4, 더한 효과는 그대로. */
    List<MobEffectInstance> allEffects() {
        List<MobEffectInstance> list = new ArrayList<>();
        if (potion != null) {
            for (MobEffectInstance mi : Potions.effectsOf(potion)) {
                list.add(new MobEffectInstance(mi.effect(), mi.isInfiniteDuration() ? mi.duration() : mi.duration() / 4, mi.amplifier(), mi.ambient(), mi.visible()));
            }
        }
        list.addAll(effects);
        return list;
    }

    /** updateColor: 효과가 없으면 0, 있으면 섞은 색. */
    private void updateColor() {
        List<MobEffectInstance> all = new ArrayList<>(potion == null ? List.<MobEffectInstance>of() : Potions.effectsOf(potion));
        all.addAll(effects);
        entityData.set(DATA_COLOR, potion == null && effects.isEmpty() ? 0 : org.domi.furnace.server.item.PotionItems.color(all));
    }

    public ParticleOptions getParticle() { return (ParticleOptions) entityData.get(DATA_PARTICLE); }

    public void setParticle(ParticleOptions particle) { entityData.set(DATA_PARTICLE, particle); }

    public int durationTicks() { return duration; }

    public void setOwner(Targetable o) {
        owner = o;
        ownerUUID = o == null ? null : NeutralMob.uuidOf(o);
    }

    /** 바닐라 getOwner: 이미 찾은 소유자, 없으면 UUID 로 레벨에서 찾는다. */
    public Targetable getOwner() {
        if (owner == null && ownerUUID != null) owner = level.getTargetableByUuid(ownerUUID);
        return owner;
    }

    public UUID ownerUuid() { return ownerUUID; }

    /** Paper setOwnerUniqueId: 소유자 객체는 비우고 UUID 만 둔다(다음에 getOwner 가 찾는다). */
    public void setOwnerUuid(UUID uuid) {
        owner = null;
        ownerUUID = uuid;
    }

    public void setDuration(int d) { duration = d; }

    public int getDuration() { return duration; }

    /** Paper World#spawn 처럼 새 객체의 기본값으로 되돌린다(빈 NBT 로 읽으면 0 이 되므로): 반경 3·지속 600·대기 20·재적용 20. */
    public void applyNewObjectDefaults() {
        setRadius(3.0F);
        duration = 600;
        waitTime = 20;
        reapplicationDelay = 20;
    }

    public int getWaitTime() { return waitTime; }

    public float getRadiusOnUse() { return radiusOnUse; }

    public float getRadiusPerTick() { return radiusPerTick; }

    public int getDurationOnUse() { return durationOnUse; }

    public int getReapplicationDelay() { return reapplicationDelay; }

    public void setReapplicationDelay(int d) { reapplicationDelay = d; }

    public void setWaitTime(int t) { waitTime = t; }

    public void setRadiusOnUse(float r) { radiusOnUse = r; }

    public void setRadiusPerTick(float r) { radiusPerTick = r; }

    public void setDurationOnUse(int d) { durationOnUse = d; }

    private boolean isWaiting() { return (Boolean) entityData.get(DATA_WAITING); }

    /** Spigot AreaEffectCloud.inactiveTick: 시간이 다 되면 사라진다. */
    @Override
    public void inactiveTick() {
        super.inactiveTick();
        if (tickCount >= waitTime + duration) discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
    }

    @Override
    public void tick() {
        double px = x(), py = y(), pz = z();
        super.tick();
        setPos(px, py, pz);
        if (tickCount >= waitTime + duration) {
            discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
            return;
        }
        boolean waiting = tickCount < waitTime;
        if (isWaiting() != waiting) entityData.set(DATA_WAITING, waiting);
        if (waiting) return;
        float radius = getRadius();
        if (radiusPerTick != 0.0F) {
            radius += radiusPerTick;
            if (radius < 0.5F) {
                discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
                return;
            }
            setRadius(radius);
        }
        if (tickCount % 5 != 0) return;
        victims.entrySet().removeIf(e -> tickCount >= e.getValue());
        List<MobEffectInstance> effects = allEffects();
        if (effects.isEmpty()) {
            victims.clear();
            return;
        }
        List<Object> targets = new ArrayList<>();
        for (Entity e : level.getEntitiesOfType(LivingEntity.class, boundingBox(), en -> ((LivingEntity) en).isAffectedByPotions() && !((LivingEntity) en).isDeadOrDying())) targets.add(e);
        level.forEachPlayerIn(boundingBox(), p -> { if (!p.vitals().isSpectator() && !p.vitals().isDeadOrDying()) targets.add(p); });
        List<Rider> hit = new ArrayList<>();
        for (Object t : targets) {
            if (victims.containsKey(t)) continue;
            double tx = t instanceof Player p ? p.x() : ((Entity) t).x(), tz = t instanceof Player p ? p.z() : ((Entity) t).z();
            double dx = tx - x(), dz = tz - z();
            if (dx * dx + dz * dz > radius * radius) continue;
            hit.add((Rider) t);
        }
        // Paper AreaEffectCloudApplyEvent: 닿은 것들을 먼저 모아 한 번 알리고, 남은 것에만 건다(취소면 빈 목록)
        for (Rider t : targets.isEmpty() ? hit : level.gameEvents().cloudApply(this, hit)) {
            victims.put(t, tickCount + reapplicationDelay);
            for (MobEffectInstance mi : effects) {
                if (mi.effect().isInstantaneous()) {
                    ThrownPotion.applyInstant(t, mi, 0.5, this, getOwner());   // 즉시 피해는 indirectMagic(구름, 주인)
                } else if (t instanceof Player p) {
                    p.vitals().addEffect(new MobEffectInstance(mi), this, org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.AREA_EFFECT_CLOUD);
                } else {
                    ((LivingEntity) t).addEffect(new MobEffectInstance(mi), org.domi.furnace.api.event.entity.EntityPotionEffectEvent.Cause.AREA_EFFECT_CLOUD);
                }
            }
            if (radiusOnUse != 0.0F) {
                radius += radiusOnUse;
                if (radius < 0.5F) {
                    discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
                    return;
                }
                setRadius(radius);
            }
            if (durationOnUse != 0) {
                duration += durationOnUse;
                if (duration <= 0) {
                    discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.DESPAWN);
                    return;
                }
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(NbtCompound tag) {
        tag.putInt("Age", tickCount);
        tag.putInt("Duration", duration);
        tag.putInt("WaitTime", waitTime);
        tag.putInt("ReapplicationDelay", reapplicationDelay);
        tag.putInt("DurationOnUse", durationOnUse);
        tag.putFloat("RadiusOnUse", radiusOnUse);
        tag.putFloat("RadiusPerTick", radiusPerTick);
        tag.putFloat("Radius", getRadius());
        tag.putString("Particle", ParticleArgument.writeToString(getParticle()));
        if (ownerUUID != null) tag.putIntArray("Owner", new int[] {(int) (ownerUUID.getMostSignificantBits() >> 32), (int) ownerUUID.getMostSignificantBits(), (int) (ownerUUID.getLeastSignificantBits() >> 32), (int) ownerUUID.getLeastSignificantBits()});
        if (fixedColor) tag.putInt("Color", getColor());
        if (potion != null) tag.putString("Potion", potion);
        if (!effects.isEmpty()) {
            NbtList l = new NbtList(NbtIo.TAG_COMPOUND);
            for (MobEffectInstance mi : effects) l.add(mi.save());
            tag.putList("Effects", l);
        }
    }

    @Override
    protected void readAdditionalSaveData(NbtCompound tag) {
        tickCount = tag.getInt("Age");
        duration = tag.getInt("Duration");
        waitTime = tag.getInt("WaitTime");
        reapplicationDelay = tag.getInt("ReapplicationDelay");
        durationOnUse = tag.getInt("DurationOnUse");
        radiusOnUse = tag.getFloat("RadiusOnUse");
        radiusPerTick = tag.getFloat("RadiusPerTick");
        setRadius(tag.getFloat("Radius"));
        if (tag.tags().get("Particle") instanceof String particle) {
            try {
                entityData.set(DATA_PARTICLE, ParticleArgument.read(new org.domi.furnace.server.command.brigadier.StringReader(particle)));
            } catch (org.domi.furnace.server.command.brigadier.CommandSyntaxException | IllegalArgumentException e) {
                org.slf4j.LoggerFactory.getLogger(AreaEffectCloud.class).warn("Couldn't load custom particle {}", particle, e);
            }
        }
        // 바닐라: 있는 칸만 바꾼다. 정한 색이 먼저라 물약·효과가 색을 덮지 않는다
        Integer color = tag.containsNumber("Color") ? (Integer) tag.getInt("Color") : customColor();
        String id = potion;
        if (tag.tags().get("Potion") instanceof String s) {
            id = org.domi.furnace.server.item.PotionItems.potion(s);
            if (id.equals(org.domi.furnace.server.item.PotionItems.EMPTY)) id = null;
        }
        List<MobEffectInstance> custom = customEffects();
        if (tag.tags().get("Effects") instanceof NbtList l) {
            custom.clear();
            for (Object o : l.items()) if (o instanceof NbtCompound ec && MobEffectInstance.load(ec) instanceof MobEffectInstance mi) custom.add(mi);
        }
        setPotionContents(id, custom, color);
        if (tag.tags().get("Owner") instanceof int[] u && u.length == 4) {
            ownerUUID = new UUID((long) u[0] << 32 | u[1] & 0xFFFFFFFFL, (long) u[2] << 32 | u[3] & 0xFFFFFFFFL);
            owner = level.getTargetableByUuid(ownerUUID);
        }
    }
}
