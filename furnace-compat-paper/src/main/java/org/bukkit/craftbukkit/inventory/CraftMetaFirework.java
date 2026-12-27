package org.bukkit.craftbukkit.inventory;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.FireworkEffect.Type;
import org.bukkit.Material;
import org.bukkit.configuration.serialization.DelegateDeserialization;
import org.bukkit.inventory.meta.FireworkMeta;

/** 폭죽 로켓: 비행 시간과 효과 목록(Fireworks:{Flight,Explosions}). */
@DelegateDeserialization(CraftMetaItem.SerializableMeta.class)
public class CraftMetaFirework extends CraftMetaItem implements FireworkMeta {

    static final ItemMetaKey FIREWORKS = new ItemMetaKey("Fireworks");
    static final ItemMetaKey FLIGHT = new ItemMetaKey("Flight", "power");
    static final ItemMetaKey EXPLOSIONS = new ItemMetaKey("Explosions", "firework-effects");
    static final ItemMetaKey EXPLOSION_COLORS = new ItemMetaKey("Colors");
    static final ItemMetaKey EXPLOSION_TYPE = new ItemMetaKey("Type");
    static final ItemMetaKey EXPLOSION_TRAIL = new ItemMetaKey("Trail");
    static final ItemMetaKey EXPLOSION_FLICKER = new ItemMetaKey("Flicker");
    static final ItemMetaKey EXPLOSION_FADE = new ItemMetaKey("FadeColors");

    private List<FireworkEffect> effects;
    private Integer power;

    CraftMetaFirework(CraftMetaItem meta) {
        super(meta);
        if (!(meta instanceof CraftMetaFirework that)) return;
        power = that.power;
        if (that.hasEffects()) effects = new ArrayList<>(that.effects);
    }

    CraftMetaFirework(CompoundTag tag) {
        super(tag);
        if (!tag.contains(FIREWORKS.NBT)) return;
        CompoundTag fireworks = tag.getCompound(FIREWORKS.NBT);
        power = (int) fireworks.getByte(FLIGHT.NBT);
        if (!fireworks.contains(EXPLOSIONS.NBT)) return;
        ListTag list = fireworks.getList(EXPLOSIONS.NBT, Tag.TAG_COMPOUND);
        effects = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            try {
                effects.add(getEffect(list.getCompound(i)));
            } catch (IllegalArgumentException unknown) {
                // 모르는 모양·범위를 넘는 색인 효과는 뺀다
            }
        }
    }

    CraftMetaFirework(Map<String, Object> map) {
        super(map);
        Integer flight = SerializableMeta.getObject(Integer.class, map, FLIGHT.BUKKIT, true);
        if (flight != null) power = flight;
        safelyAddEffects(SerializableMeta.getObject(Iterable.class, map, EXPLOSIONS.BUKKIT, true));
    }

    static FireworkEffect getEffect(CompoundTag explosion) {
        FireworkEffect.Builder effect = FireworkEffect.builder()
                .flicker(explosion.getBoolean(EXPLOSION_FLICKER.NBT))
                .trail(explosion.getBoolean(EXPLOSION_TRAIL.NBT))
                .with(getEffectType(255 & explosion.getByte(EXPLOSION_TYPE.NBT)));
        int[] colors = explosion.getIntArray(EXPLOSION_COLORS.NBT);
        if (colors.length == 0) effect.withColor(Color.WHITE);   // 색이 없으면 만들 수 없어 Paper 도 흰색을 넣는다
        for (int color : colors) effect.withColor(Color.fromRGB(color));
        for (int color : explosion.getIntArray(EXPLOSION_FADE.NBT)) effect.withFade(Color.fromRGB(color));
        return effect.build();
    }

    static CompoundTag getExplosion(FireworkEffect effect) {
        CompoundTag explosion = new CompoundTag();
        if (effect.hasFlicker()) explosion.putBoolean(EXPLOSION_FLICKER.NBT, true);
        if (effect.hasTrail()) explosion.putBoolean(EXPLOSION_TRAIL.NBT, true);
        addColors(explosion, EXPLOSION_COLORS, effect.getColors());
        addColors(explosion, EXPLOSION_FADE, effect.getFadeColors());
        explosion.putByte(EXPLOSION_TYPE.NBT, (byte) getNBT(effect.getType()));
        return explosion;
    }

    public static int getNBT(Type type) {
        if (type == Type.BALL) return 0;
        if (type == Type.BALL_LARGE) return 1;
        if (type == Type.STAR) return 2;
        if (type == Type.CREEPER) return 3;
        if (type == Type.BURST) return 4;
        throw new IllegalArgumentException("Unknown effect type " + type);
    }

    static Type getEffectType(int nbt) {
        return switch (nbt) {
            case 0 -> Type.BALL;
            case 1 -> Type.BALL_LARGE;
            case 2 -> Type.STAR;
            case 3 -> Type.CREEPER;
            case 4 -> Type.BURST;
            default -> throw new IllegalArgumentException("Unknown effect type " + nbt);
        };
    }

    static void addColors(CompoundTag compound, ItemMetaKey key, List<Color> colors) {
        if (!colors.isEmpty()) compound.putIntArray(key.NBT, colors.stream().mapToInt(Color::asRGB).toArray());
    }

    @Override
    public boolean hasEffects() { return effects != null && !effects.isEmpty(); }

    void safelyAddEffects(Iterable<?> collection) {
        if (collection == null || collection instanceof Collection<?> c && c.isEmpty()) return;
        if (effects == null) effects = new ArrayList<>();
        for (Object o : collection) {
            Preconditions.checkArgument(o instanceof FireworkEffect, "%s in %s is not a FireworkEffect", o, collection);
            effects.add((FireworkEffect) o);
        }
    }

    @Override
    void applyToItem(CompoundTag itemTag) {
        super.applyToItem(itemTag);
        if (isFireworkEmpty()) return;
        CompoundTag fireworks = itemTag.getCompound(FIREWORKS.NBT);
        if (hasEffects()) {
            ListTag list = new ListTag();
            for (FireworkEffect effect : effects) list.add(getExplosion(effect));
            fireworks.put(EXPLOSIONS.NBT, list);
        }
        if (hasPower()) fireworks.putByte(FLIGHT.NBT, power.byteValue());
        itemTag.put(FIREWORKS.NBT, fireworks);
    }

    @Override
    boolean applicableTo(Material type) { return type == Material.FIREWORK_ROCKET; }

    @Override
    boolean isEmpty() { return super.isEmpty() && isFireworkEmpty(); }

    boolean isFireworkEmpty() { return !hasEffects() && !hasPower(); }

    boolean hasPower() { return power != null && power != 0; }

    @Override
    boolean equalsCommon(CraftMetaItem meta) {
        if (!super.equalsCommon(meta)) return false;
        return !(meta instanceof CraftMetaFirework that)
                || (hasPower() ? that.hasPower() && Objects.equals(power, that.power) : !that.hasPower())
                && (hasEffects() ? that.hasEffects() && effects.equals(that.effects) : !that.hasEffects());
    }

    @Override
    boolean notUncommon(CraftMetaItem meta) { return super.notUncommon(meta) && (meta instanceof CraftMetaFirework || isFireworkEmpty()); }

    @Override
    int applyHash() {
        int original = super.applyHash();
        int hash = original;
        if (hasPower()) hash = 61 * hash + power;
        if (hasEffects()) hash = 61 * hash + 13 * effects.hashCode();
        return hash != original ? CraftMetaFirework.class.hashCode() ^ hash : hash;
    }

    @Override
    ImmutableMap.Builder<String, Object> serialize(ImmutableMap.Builder<String, Object> builder) {
        super.serialize(builder);
        if (hasEffects()) builder.put(EXPLOSIONS.BUKKIT, ImmutableList.copyOf(effects));
        if (hasPower()) builder.put(FLIGHT.BUKKIT, power);
        return builder;
    }

    @Override
    public CraftMetaFirework clone() {
        CraftMetaFirework c = (CraftMetaFirework) super.clone();
        if (effects != null) c.effects = new ArrayList<>(effects);
        return c;
    }

    @Override
    public void addEffect(FireworkEffect effect) {
        Preconditions.checkArgument(effect != null, "FireworkEffect cannot be null");
        if (effects == null) effects = new ArrayList<>();
        effects.add(effect);
    }

    @Override
    public void addEffects(FireworkEffect... effects) {
        Preconditions.checkArgument(effects != null, "effects cannot be null");
        if (effects.length == 0) return;
        if (this.effects == null) this.effects = new ArrayList<>();
        for (FireworkEffect effect : effects) {
            Preconditions.checkArgument(effect != null, "effects cannot contain null FireworkEffect");
            this.effects.add(effect);
        }
    }

    @Override
    public void addEffects(Iterable<FireworkEffect> effects) {
        Preconditions.checkArgument(effects != null, "effects cannot be null");
        safelyAddEffects(effects);
    }

    @Override
    public List<FireworkEffect> getEffects() { return effects == null ? ImmutableList.of() : ImmutableList.copyOf(effects); }

    @Override
    public int getEffectsSize() { return effects == null ? 0 : effects.size(); }

    @Override
    public void removeEffect(int index) {
        if (effects == null) throw new IndexOutOfBoundsException("Index: " + index + ", Size: 0");
        effects.remove(index);
    }

    @Override
    public void clearEffects() { effects = null; }

    @Override
    public int getPower() { return hasPower() ? power : 0; }

    @Override
    public void setPower(int power) {
        Preconditions.checkArgument(power >= 0, "power cannot be less than zero: %s", power);
        Preconditions.checkArgument(power < 128, "power cannot be more than 127: %s", power);
        this.power = power;
    }
}
