package org.bukkit.craftbukkit.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Particle;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.Color;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.domi.furnace.api.entity.AreaEffectCloudState;
import org.domi.furnace.api.entity.MobEffect;
import org.domi.furnace.compat.paper.EntityStates;

/** AREA_EFFECT_CLOUD 의 감싸개(Paper CraftAreaEffectCloud 이름·상위). 핸들 값을 그대로 읽고 쓴다. */
public class CraftAreaEffectCloud extends org.bukkit.craftbukkit.entity.CraftEntity implements org.bukkit.entity.AreaEffectCloud {

    private static final Class<AreaEffectCloudState> S = AreaEffectCloudState.class;

    public CraftAreaEffectCloud(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftAreaEffectCloud(server, entity)}. */
    public CraftAreaEffectCloud(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.AreaEffectCloud entity) { super(server, entity); }

    @Override public float getRadius() { return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::radius, 0F, "AreaEffectCloud#getRadius"); }

    @Override public void setRadius(float value) { EntityStates.write(furnaceHandle(), S, s -> s.setRadius(value), "AreaEffectCloud#setRadius"); }

    @Override public float getRadiusOnUse() { return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::radiusOnUse, 0F, "AreaEffectCloud#getRadiusOnUse"); }

    @Override public void setRadiusOnUse(float value) { EntityStates.write(furnaceHandle(), S, s -> s.setRadiusOnUse(value), "AreaEffectCloud#setRadiusOnUse"); }

    @Override public float getRadiusPerTick() { return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::radiusPerTick, 0F, "AreaEffectCloud#getRadiusPerTick"); }

    @Override public void setRadiusPerTick(float value) { EntityStates.write(furnaceHandle(), S, s -> s.setRadiusPerTick(value), "AreaEffectCloud#setRadiusPerTick"); }

    @Override public int getDuration() { return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::duration, 0, "AreaEffectCloud#getDuration"); }

    @Override public void setDuration(int value) { EntityStates.write(furnaceHandle(), S, s -> s.setDuration(value), "AreaEffectCloud#setDuration"); }

    @Override public int getDurationOnUse() { return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::durationOnUse, 0, "AreaEffectCloud#getDurationOnUse"); }

    @Override public void setDurationOnUse(int value) { EntityStates.write(furnaceHandle(), S, s -> s.setDurationOnUse(value), "AreaEffectCloud#setDurationOnUse"); }

    @Override public int getWaitTime() { return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::waitTime, 0, "AreaEffectCloud#getWaitTime"); }

    @Override public void setWaitTime(int value) { EntityStates.write(furnaceHandle(), S, s -> s.setWaitTime(value), "AreaEffectCloud#setWaitTime"); }

    @Override public int getReapplicationDelay() { return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::reapplicationDelay, 0, "AreaEffectCloud#getReapplicationDelay"); }

    @Override public void setReapplicationDelay(int value) { EntityStates.write(furnaceHandle(), S, s -> s.setReapplicationDelay(value), "AreaEffectCloud#setReapplicationDelay"); }

    // ---- 효과·물약·색

    private List<MobEffect> customEffects() {
        return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::customEffects, List.<MobEffect>of(), "AreaEffectCloud#getCustomEffects");
    }

    private static int indexOf(List<MobEffect> list, PotionEffectType type) {
        String key = type.getKey().toString();
        for (int i = 0; i < list.size(); i++) if (list.get(i).type().equals(key)) return i;
        return -1;
    }

    @Override public boolean hasCustomEffects() { return !customEffects().isEmpty(); }

    @Override
    public List<PotionEffect> getCustomEffects() {
        List<PotionEffect> out = new ArrayList<>();
        for (MobEffect m : customEffects()) out.add(CraftLivingEntity.toBukkit(m));
        return List.copyOf(out);
    }

    @Override
    public boolean addCustomEffect(PotionEffect effect, boolean override) {
        if (effect == null) throw new IllegalArgumentException("effect cannot be null");
        List<MobEffect> list = new ArrayList<>(customEffects());
        int i = indexOf(list, effect.getType());
        MobEffect m = CraftLivingEntity.toFurnace(effect);
        if (i != -1) {
            if (!override) return false;
            list.set(i, m);
        } else {
            list.add(m);
        }
        EntityStates.write(furnaceHandle(), S, s -> s.setCustomEffects(list), "AreaEffectCloud#addCustomEffect");
        return true;
    }

    @Override
    public boolean removeCustomEffect(PotionEffectType type) {
        List<MobEffect> list = new ArrayList<>(customEffects());
        int i = indexOf(list, type);
        if (i == -1) return false;
        list.remove(i);
        EntityStates.write(furnaceHandle(), S, s -> s.setCustomEffects(list), "AreaEffectCloud#removeCustomEffect");
        return true;
    }

    @Override public boolean hasCustomEffect(PotionEffectType type) { return indexOf(customEffects(), type) != -1; }

    @Override public void clearCustomEffects() { EntityStates.write(furnaceHandle(), S, s -> s.setCustomEffects(List.of()), "AreaEffectCloud#clearCustomEffects"); }

    @Override
    public PotionType getBasePotionType() {
        String key = EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::basePotion, null, "AreaEffectCloud#getBasePotionType");
        return key == null ? null : PotionType.byKey(org.bukkit.NamespacedKey.fromString(key));
    }

    @Override
    public void setBasePotionType(PotionType type) {
        String key = type == null ? null : type.getKey().toString();
        EntityStates.write(furnaceHandle(), S, s -> s.setBasePotion(key), "AreaEffectCloud#setBasePotionType");
    }

    @Override
    @Deprecated
    public PotionData getBasePotionData() {
        PotionType t = getBasePotionType();
        if (t == null) return new PotionData(PotionType.WATER);
        String name = t.name();
        if (name.startsWith("LONG_")) return new PotionData(PotionType.valueOf(name.substring(5)), true, false);
        if (name.startsWith("STRONG_")) return new PotionData(PotionType.valueOf(name.substring(7)), false, true);
        return new PotionData(t);
    }

    @Override
    @Deprecated
    public void setBasePotionData(PotionData data) {
        if (data == null) throw new IllegalArgumentException("PotionData cannot be null");
        String name = data.getType().name();
        if (data.isUpgraded()) name = "STRONG_" + name;
        else if (data.isExtended()) name = "LONG_" + name;
        setBasePotionType(PotionType.valueOf(name));
    }

    @Override
    public Color getColor() {
        return Color.fromRGB(EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::color, 0, "AreaEffectCloud#getColor") & 0xFFFFFF);
    }

    @Override
    public void setColor(Color color) {
        Integer rgb = color == null ? null : color.asRGB();
        EntityStates.write(furnaceHandle(), S, s -> s.setCustomColor(rgb), "AreaEffectCloud#setColor");
    }

    // ---- 입자·소유자

    @Override
    public Particle getParticle() {
        String key = EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::particleType, null, "AreaEffectCloud#getParticle");
        return key == null ? null : Particle.byKey(org.bukkit.NamespacedKey.fromString(key));
    }

    @Override
    public <T> void setParticle(Particle particle, T data) {
        var effect = org.domi.furnace.compat.paper.CompatEffects.particle(particle, data);
        EntityStates.write(furnaceHandle(), S, s -> s.setParticle(effect), "AreaEffectCloud#setParticle");
    }

    @Override
    public UUID getOwnerUniqueId() { return EntityStates.read(furnaceHandle(), S, AreaEffectCloudState::ownerId, null, "AreaEffectCloud#getOwnerUniqueId"); }

    @Override
    public void setOwnerUniqueId(UUID uuid) { EntityStates.write(furnaceHandle(), S, s -> s.setOwnerId(uuid), "AreaEffectCloud#setOwnerUniqueId"); }

    /** 소유자를 UUID 로 찾는다(플레이어는 어디서나, 아니면 구름의 월드에서 — 투사체 getShooter 와 같은 길). 없으면 null. */
    @Override
    public ProjectileSource getSource() {
        UUID id = getOwnerUniqueId();
        if (id == null) return null;
        var player = org.bukkit.Bukkit.getPlayer(id);
        if (player != null) return player;
        var world = getWorld() instanceof org.bukkit.craftbukkit.CraftWorld cw ? cw.furnaceHandle() : org.domi.furnace.compat.paper.Compat.furnace().world(furnaceHandle().location().world());
        return org.domi.furnace.compat.paper.Compat.entityByUuid(world, id) instanceof ProjectileSource s ? s : null;
    }

    @Override
    public void setSource(ProjectileSource source) {
        setOwnerUniqueId(source instanceof CraftLivingEntity e ? e.getUniqueId() : null);
    }
}
