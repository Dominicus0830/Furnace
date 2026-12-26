package org.bukkit.craftbukkit.potion;

import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

/** CraftBukkit 1.20.1 CraftPotionUtil: PotionData(종류·강화·연장) ↔ 바닐라 potion 키, 키의 효과, NMS 효과 변환. */
public class CraftPotionUtil {

    private static final Map<PotionType, String> NAMES = Map.ofEntries(
            Map.entry(PotionType.UNCRAFTABLE, "empty"), Map.entry(PotionType.WATER, "water"), Map.entry(PotionType.MUNDANE, "mundane"),
            Map.entry(PotionType.THICK, "thick"), Map.entry(PotionType.AWKWARD, "awkward"), Map.entry(PotionType.NIGHT_VISION, "night_vision"),
            Map.entry(PotionType.INVISIBILITY, "invisibility"), Map.entry(PotionType.JUMP, "leaping"), Map.entry(PotionType.FIRE_RESISTANCE, "fire_resistance"),
            Map.entry(PotionType.SPEED, "swiftness"), Map.entry(PotionType.SLOWNESS, "slowness"), Map.entry(PotionType.WATER_BREATHING, "water_breathing"),
            Map.entry(PotionType.INSTANT_HEAL, "healing"), Map.entry(PotionType.INSTANT_DAMAGE, "harming"), Map.entry(PotionType.POISON, "poison"),
            Map.entry(PotionType.REGEN, "regeneration"), Map.entry(PotionType.STRENGTH, "strength"), Map.entry(PotionType.WEAKNESS, "weakness"),
            Map.entry(PotionType.LUCK, "luck"), Map.entry(PotionType.TURTLE_MASTER, "turtle_master"), Map.entry(PotionType.SLOW_FALLING, "slow_falling"));

    /** 키(이름) → 그 물약의 효과(바닐라 1.20.1 Potions). 없는 키는 효과가 없다. */
    private static final Map<String, List<PotionEffect>> EFFECTS = Map.ofEntries(
            Map.entry("water", List.of()),
            Map.entry("mundane", List.of()),
            Map.entry("thick", List.of()),
            Map.entry("awkward", List.of()),
            Map.entry("night_vision", List.of(e(PotionEffectType.NIGHT_VISION, 3600, 0))),
            Map.entry("long_night_vision", List.of(e(PotionEffectType.NIGHT_VISION, 9600, 0))),
            Map.entry("invisibility", List.of(e(PotionEffectType.INVISIBILITY, 3600, 0))),
            Map.entry("long_invisibility", List.of(e(PotionEffectType.INVISIBILITY, 9600, 0))),
            Map.entry("leaping", List.of(e(PotionEffectType.JUMP, 3600, 0))),
            Map.entry("long_leaping", List.of(e(PotionEffectType.JUMP, 9600, 0))),
            Map.entry("strong_leaping", List.of(e(PotionEffectType.JUMP, 1800, 1))),
            Map.entry("fire_resistance", List.of(e(PotionEffectType.FIRE_RESISTANCE, 3600, 0))),
            Map.entry("long_fire_resistance", List.of(e(PotionEffectType.FIRE_RESISTANCE, 9600, 0))),
            Map.entry("swiftness", List.of(e(PotionEffectType.SPEED, 3600, 0))),
            Map.entry("long_swiftness", List.of(e(PotionEffectType.SPEED, 9600, 0))),
            Map.entry("strong_swiftness", List.of(e(PotionEffectType.SPEED, 1800, 1))),
            Map.entry("slowness", List.of(e(PotionEffectType.SLOW, 1800, 0))),
            Map.entry("long_slowness", List.of(e(PotionEffectType.SLOW, 4800, 0))),
            Map.entry("strong_slowness", List.of(e(PotionEffectType.SLOW, 400, 3))),
            Map.entry("water_breathing", List.of(e(PotionEffectType.WATER_BREATHING, 3600, 0))),
            Map.entry("long_water_breathing", List.of(e(PotionEffectType.WATER_BREATHING, 9600, 0))),
            Map.entry("healing", List.of(e(PotionEffectType.HEAL, 1, 0))),
            Map.entry("strong_healing", List.of(e(PotionEffectType.HEAL, 1, 1))),
            Map.entry("harming", List.of(e(PotionEffectType.HARM, 1, 0))),
            Map.entry("strong_harming", List.of(e(PotionEffectType.HARM, 1, 1))),
            Map.entry("poison", List.of(e(PotionEffectType.POISON, 900, 0))),
            Map.entry("long_poison", List.of(e(PotionEffectType.POISON, 1800, 0))),
            Map.entry("strong_poison", List.of(e(PotionEffectType.POISON, 432, 1))),
            Map.entry("regeneration", List.of(e(PotionEffectType.REGENERATION, 900, 0))),
            Map.entry("long_regeneration", List.of(e(PotionEffectType.REGENERATION, 1800, 0))),
            Map.entry("strong_regeneration", List.of(e(PotionEffectType.REGENERATION, 450, 1))),
            Map.entry("strength", List.of(e(PotionEffectType.INCREASE_DAMAGE, 3600, 0))),
            Map.entry("long_strength", List.of(e(PotionEffectType.INCREASE_DAMAGE, 9600, 0))),
            Map.entry("strong_strength", List.of(e(PotionEffectType.INCREASE_DAMAGE, 1800, 1))),
            Map.entry("weakness", List.of(e(PotionEffectType.WEAKNESS, 1800, 0))),
            Map.entry("long_weakness", List.of(e(PotionEffectType.WEAKNESS, 4800, 0))),
            Map.entry("luck", List.of(e(PotionEffectType.LUCK, 6000, 0))),
            Map.entry("turtle_master", List.of(e(PotionEffectType.SLOW, 400, 3), e(PotionEffectType.DAMAGE_RESISTANCE, 400, 2))),
            Map.entry("long_turtle_master", List.of(e(PotionEffectType.SLOW, 800, 3), e(PotionEffectType.DAMAGE_RESISTANCE, 800, 2))),
            Map.entry("strong_turtle_master", List.of(e(PotionEffectType.SLOW, 400, 5), e(PotionEffectType.DAMAGE_RESISTANCE, 400, 3))),
            Map.entry("slow_falling", List.of(e(PotionEffectType.SLOW_FALLING, 1800, 0))),
            Map.entry("long_slow_falling", List.of(e(PotionEffectType.SLOW_FALLING, 4800, 0))));

    private static PotionEffect e(PotionEffectType type, int duration, int amplifier) { return new PotionEffect(type, duration, amplifier, false, true, true); }

    public static List<PotionEffect> effects(String key) { return EFFECTS.getOrDefault(key.substring(key.indexOf(':') + 1), List.of()); }

    public static String fromBukkit(PotionData data) {
        if (data == null) return null;
        String name = NAMES.get(data.getType());
        if (data.isUpgraded()) name = "strong_" + name;
        else if (data.isExtended()) name = "long_" + name;
        return "minecraft:" + name;
    }

    /** potion 키 → PotionData. 모르는 키(데이터 팩·플러그인 물약)면 UNCRAFTABLE. */
    public static PotionData toBukkit(String key) {
        if (key == null) return null;
        String name = key.substring(key.indexOf(':') + 1);
        boolean upgraded = name.startsWith("strong_"), extended = name.startsWith("long_");
        if (upgraded) name = name.substring(7);
        else if (extended) name = name.substring(5);
        for (var entry : NAMES.entrySet()) {
            if (entry.getValue().equals(name)) return new PotionData(entry.getKey(), extended, upgraded);
        }
        return new PotionData(PotionType.UNCRAFTABLE);
    }

    public static MobEffectInstance fromBukkit(PotionEffect effect) {
        Holder<MobEffect> type = CraftPotionEffectType.bukkitToMinecraftHolder(effect.getType());
        return new MobEffectInstance(type, effect.getDuration(), effect.getAmplifier(), effect.isAmbient(), effect.hasParticles(), effect.hasIcon());
    }

    public static PotionEffect toBukkit(MobEffectInstance effect) {
        PotionEffectType type = CraftPotionEffectType.minecraftHolderToBukkit(effect.getEffect());
        int amp = effect.getAmplifier();
        int duration = effect.getDuration();
        boolean ambient = effect.isAmbient();
        boolean particles = effect.isVisible();
        return new PotionEffect(type, duration, amp, ambient, particles, effect.showIcon(),
                effect.hiddenEffect == null ? null : toBukkit(effect.hiddenEffect));
    }

    public static boolean equals(Holder<MobEffect> mobEffect, PotionEffectType type) {
        PotionEffectType typeV = CraftPotionEffectType.minecraftHolderToBukkit(mobEffect);
        return typeV.equals(type);
    }
}
