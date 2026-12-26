// 상태 효과 종류 — minecraft:mob_effect 레지스트리 1.21.1 의 39종(레지스트리 순서). 상수 이름은 키를 대문자로 한 것이다.
// 분류·즉시 여부는 바닐라 정의 값이다(서버 effect.MobEffect 와 같은지 시험이 본다). 색·속성 수정치는 서버 데이터라 두지 않는다.
package org.bukkit.potion;

import java.util.Arrays;
import java.util.HashMap;

import com.google.common.base.Preconditions;
import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;
import com.google.common.collect.Lists;
import org.bukkit.Color;
import org.bukkit.Registry;
import org.bukkit.Translatable;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;

/** 상태 효과 종류. 키(minecraft:speed)로 구분한다. Paper 처럼 추상 클래스이고 같은 키는 같은 객체다. */
public abstract class PotionEffectType implements Keyed {

    private static final Map<String, PotionEffectType> BY_KEY = new LinkedHashMap<>();
    private static final Map<Integer, PotionEffectType> BY_ID = new LinkedHashMap<>();

    public static final PotionEffectType SPEED = create(1, "speed", PotionEffectTypeCategory.BENEFICIAL, false, "SPEED");








    public static final PotionEffectType REGENERATION = create(10, "regeneration", PotionEffectTypeCategory.BENEFICIAL, false, "REGENERATION");

    public static final PotionEffectType FIRE_RESISTANCE = create(12, "fire_resistance", PotionEffectTypeCategory.BENEFICIAL, false, "FIRE_RESISTANCE");
    public static final PotionEffectType WATER_BREATHING = create(13, "water_breathing", PotionEffectTypeCategory.BENEFICIAL, false, "WATER_BREATHING");
    public static final PotionEffectType INVISIBILITY = create(14, "invisibility", PotionEffectTypeCategory.BENEFICIAL, false, "INVISIBILITY");
    public static final PotionEffectType BLINDNESS = create(15, "blindness", PotionEffectTypeCategory.HARMFUL, false, "BLINDNESS");
    public static final PotionEffectType NIGHT_VISION = create(16, "night_vision", PotionEffectTypeCategory.BENEFICIAL, false, "NIGHT_VISION");
    public static final PotionEffectType HUNGER = create(17, "hunger", PotionEffectTypeCategory.HARMFUL, false, "HUNGER");
    public static final PotionEffectType WEAKNESS = create(18, "weakness", PotionEffectTypeCategory.HARMFUL, false, "WEAKNESS");
    public static final PotionEffectType POISON = create(19, "poison", PotionEffectTypeCategory.HARMFUL, false, "POISON");
    public static final PotionEffectType WITHER = create(20, "wither", PotionEffectTypeCategory.HARMFUL, false, "WITHER");
    public static final PotionEffectType HEALTH_BOOST = create(21, "health_boost", PotionEffectTypeCategory.BENEFICIAL, false, "HEALTH_BOOST");
    public static final PotionEffectType ABSORPTION = create(22, "absorption", PotionEffectTypeCategory.BENEFICIAL, false, "ABSORPTION");
    public static final PotionEffectType SATURATION = create(23, "saturation", PotionEffectTypeCategory.BENEFICIAL, true, "SATURATION");
    public static final PotionEffectType GLOWING = create(24, "glowing", PotionEffectTypeCategory.NEUTRAL, false, "GLOWING");
    public static final PotionEffectType LEVITATION = create(25, "levitation", PotionEffectTypeCategory.HARMFUL, false, "LEVITATION");
    public static final PotionEffectType LUCK = create(26, "luck", PotionEffectTypeCategory.BENEFICIAL, false, "LUCK");
    public static final PotionEffectType UNLUCK = create(27, "unluck", PotionEffectTypeCategory.HARMFUL, false, "UNLUCK");
    public static final PotionEffectType SLOW_FALLING = create(28, "slow_falling", PotionEffectTypeCategory.BENEFICIAL, false, "SLOW_FALLING");
    public static final PotionEffectType CONDUIT_POWER = create(29, "conduit_power", PotionEffectTypeCategory.BENEFICIAL, false, "CONDUIT_POWER");
    public static final PotionEffectType DOLPHINS_GRACE = create(30, "dolphins_grace", PotionEffectTypeCategory.BENEFICIAL, false, "DOLPHINS_GRACE");
    public static final PotionEffectType BAD_OMEN = create(31, "bad_omen", PotionEffectTypeCategory.NEUTRAL, false, "BAD_OMEN");
    public static final PotionEffectType HERO_OF_THE_VILLAGE = create(32, "hero_of_the_village", PotionEffectTypeCategory.BENEFICIAL, false, "HERO_OF_THE_VILLAGE");
    public static final PotionEffectType DARKNESS = create(33, "darkness", PotionEffectTypeCategory.HARMFUL, false, "DARKNESS");







    private static PotionEffectType create(int id, String key, PotionEffectTypeCategory category, boolean instant, String legacyName) {
        PotionEffectType t = org.domi.furnace.compat.paper.PotionEffectTypes.vanilla(id, NamespacedKey.minecraft(key), category, instant, legacyName);
        BY_KEY.put(t.getKey().toString(), t);
        BY_ID.put(id, t);
        return t;
    }

    public PotionEffectType() {}

    /**
     * Creates a PotionEffect from this PotionEffectType, applying duration
     * modifiers and checks.
     *
     * @param duration time in ticks
     * @param amplifier the effect's amplifier
     * @return a resulting potion effect
     * @see PotionBrewer#createEffect(PotionEffectType, int, int)
     */
    @NotNull
    public PotionEffect createEffect(int duration, int amplifier) {
        return new PotionEffect(this, isInstant() ? 1 : (int) (duration * getDurationModifier()), amplifier);
    }

    /** Paper: 효과 색(바닐라 MobEffect.getColor). */
    public Color getColor() {
        int rgb = org.domi.furnace.compat.paper.Compat.furnace().gameRegistries().mobEffectColor(getKey().toString());
        Preconditions.checkState(rgb >= 0, "Unknown effect color for %s", getKey());
        return Color.fromRGB(rgb);
    }

    /** 즉시 효과인가(즉시 회복·즉시 피해·포화). */
    public abstract boolean isInstant();



    /** @deprecated 늘 1.0(Bukkit 과 같다). */
    @Deprecated
    public abstract double getDurationModifier();

    /**
     * Returns the unique ID of this type.
     *
     * @return Unique ID
     * @deprecated Magic value
     */
    @Deprecated
    public int getId() {
        return id;
    }

    /** @deprecated 옛 이름(SLOW, INCREASE_DAMAGE …). 옛 이름이 없는 새 효과는 키 문자열. */
    @Deprecated
    public abstract String getName();

    /** 번역 키(effect.minecraft.speed). */
    public String translationKey() { return "effect." + getKey().getNamespace() + "." + getKey().getKey(); }

    /** @deprecated 키로 찾는다. 없으면 null. */
    @Deprecated
    public static PotionEffectType getByKey(NamespacedKey key) { return key == null ? null : BY_KEY.get(key.toString()); }

    /** @deprecated 옛 번호로 찾는다. 없으면 null. */
    @Deprecated
    public static PotionEffectType getById(int id) { return BY_ID.get(id); }

    /**
     * @deprecated 키 문자열(대소문자 무시, 이름공간 생략 가능)로 찾는다. 옛 이름(SLOW·INCREASE_DAMAGE)은 Paper 처럼 플러그인 클래스를 올릴 때
     * 바꾼 다리(compat.nms.ApiRenames)가 먼저 새 이름으로 바꿔 넘긴다 — 이 메서드 자체는 옛 이름을 모른다(Bukkit 과 같다).
     */
    @Deprecated
    public static PotionEffectType getByName(String name) {
        if (name == null) throw new IllegalArgumentException("name cannot be null");
        NamespacedKey k = NamespacedKey.fromString(name.toLowerCase(Locale.ROOT));
        return k == null ? null : BY_KEY.get(k.toString());
    }

    /** @deprecated 모든 종류(레지스트리 순서). */
    @Deprecated
    public static PotionEffectType[] values() { return BY_KEY.values().toArray(new PotionEffectType[0]); }

    /** 호환 모듈 전용: 키 문자열(minecraft:speed)로. 없으면 null. */
    public static PotionEffectType fromKey(String key) {
        if (key == null) return null;
        return BY_KEY.get(key.indexOf(':') < 0 ? "minecraft:" + key : key);
    }

    /** 호환 모듈 전용: 모든 종류(바꿀 수 없음). */
    public static java.util.Collection<PotionEffectType> all() { return Collections.unmodifiableCollection(BY_KEY.values()); }

    @Override
    public boolean equals(Object o) { return this == o || o instanceof PotionEffectType t && t.getKey().equals(getKey()); }

    @Override
    public int hashCode() { return getKey().hashCode(); }

    @Override
    public String toString() { return "CraftPotionEffectType[" + getKey() + "]"; }

    /**
     * Category of {@link PotionEffectType}s
     */
    public enum Category {

        BENEFICIAL(net.kyori.adventure.text.format.NamedTextColor.BLUE),
        HARMFUL(net.kyori.adventure.text.format.NamedTextColor.RED),
        NEUTRAL(net.kyori.adventure.text.format.NamedTextColor.BLUE);

        private final net.kyori.adventure.text.format.TextColor color;

        Category(net.kyori.adventure.text.format.TextColor color) {
            this.color = color;
        }

        /**
         * Gets the text color used when displaying potions
         * of this category.
         *
         * @return the text color
         */
        @NotNull
        public net.kyori.adventure.text.format.TextColor getColor() {
            return color;
        }
    }

    /**
     * Decreases movement speed.
     */
    public static final PotionEffectType SLOW = new PotionEffectTypeWrapper(2, "slowness");

    /**
     * Increases dig speed.
     */
    public static final PotionEffectType FAST_DIGGING = new PotionEffectTypeWrapper(3, "haste");

    /**
     * Decreases dig speed.
     */
    public static final PotionEffectType SLOW_DIGGING = new PotionEffectTypeWrapper(4, "mining_fatigue");

    /**
     * Increases damage dealt.
     */
    public static final PotionEffectType INCREASE_DAMAGE = new PotionEffectTypeWrapper(5, "strength");

    /**
     * Heals an entity.
     */
    public static final PotionEffectType HEAL = new PotionEffectTypeWrapper(6, "instant_health");

    /**
     * Hurts an entity.
     */
    public static final PotionEffectType HARM = new PotionEffectTypeWrapper(7, "instant_damage");

    /**
     * Increases jump height.
     */
    public static final PotionEffectType JUMP = new PotionEffectTypeWrapper(8, "jump_boost");

    /**
     * Warps vision on the client.
     */
    public static final PotionEffectType CONFUSION = new PotionEffectTypeWrapper(9, "nausea");

    /**
     * Decreases damage dealt to an entity.
     */
    public static final PotionEffectType DAMAGE_RESISTANCE = new PotionEffectTypeWrapper(11, "resistance");

    private final int id;

    private final NamespacedKey key;

    protected PotionEffectType(int id, @NotNull NamespacedKey key) {
        this.id = id;
        this.key = key;
    }

    @NotNull
    @Override
    public NamespacedKey getKey() {
       return key;
    }

    private static final PotionEffectType[] byId = new PotionEffectType[34];

    private static final Map<String, PotionEffectType> byName = new HashMap<String, PotionEffectType>();

    private static final Map<NamespacedKey, PotionEffectType> byKey = new HashMap<NamespacedKey, PotionEffectType>();

    // will break on updates.
    private static boolean acceptingNew = true;

    /**
     * Registers an effect type with the given object.
     * <p>
     * Generally not to be used from within a plugin.
     *
     * @param type PotionType to register
     */
    public static void registerPotionEffectType(@NotNull PotionEffectType type) {
        if (byId[type.id] != null || byName.containsKey(type.getName().toLowerCase(java.util.Locale.ENGLISH)) || byKey.containsKey(type.key)) {
            throw new IllegalArgumentException("Cannot set already-set type");
        } else if (!acceptingNew) {
            throw new IllegalStateException(
                    "No longer accepting new potion effect types (can only be done by the server implementation)");
        }

        byId[type.id] = type;
        byName.put(type.getName().toLowerCase(java.util.Locale.ENGLISH), type);
        byKey.put(type.key, type);
    }

    /**
     * Stops accepting any effect type registrations.
     */
    public static void stopAcceptingRegistrations() {
        acceptingNew = false;
    }
}
