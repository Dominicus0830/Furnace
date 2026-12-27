package org.bukkit.craftbukkit.potion;

import com.google.common.base.Preconditions;
import com.google.common.collect.BiMap;
import com.google.common.collect.ImmutableBiMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

/** CraftBukkit 1.20.1 CraftPotionUtil: PotionData(종류·강화·연장) ↔ 바닐라 potion 키, 키의 효과, NMS 효과 변환. */
public class CraftPotionUtil {

    private static final BiMap<PotionType, String> REGULAR = ImmutableBiMap.<PotionType, String>builder()
            .put(PotionType.UNCRAFTABLE, "empty").put(PotionType.WATER, "water").put(PotionType.MUNDANE, "mundane").put(PotionType.THICK, "thick")
            .put(PotionType.AWKWARD, "awkward").put(PotionType.NIGHT_VISION, "night_vision").put(PotionType.INVISIBILITY, "invisibility")
            .put(PotionType.JUMP, "leaping").put(PotionType.FIRE_RESISTANCE, "fire_resistance").put(PotionType.SPEED, "swiftness")
            .put(PotionType.SLOWNESS, "slowness").put(PotionType.WATER_BREATHING, "water_breathing").put(PotionType.INSTANT_HEAL, "healing")
            .put(PotionType.INSTANT_DAMAGE, "harming").put(PotionType.POISON, "poison").put(PotionType.REGEN, "regeneration")
            .put(PotionType.STRENGTH, "strength").put(PotionType.WEAKNESS, "weakness").put(PotionType.LUCK, "luck")
            .put(PotionType.TURTLE_MASTER, "turtle_master").put(PotionType.SLOW_FALLING, "slow_falling").build();
    private static final BiMap<PotionType, String> STRONG = prefixed("strong_", PotionType.JUMP, PotionType.SPEED, PotionType.INSTANT_HEAL,
            PotionType.INSTANT_DAMAGE, PotionType.POISON, PotionType.REGEN, PotionType.STRENGTH, PotionType.SLOWNESS, PotionType.TURTLE_MASTER);
    private static final BiMap<PotionType, String> LONG = prefixed("long_", PotionType.NIGHT_VISION, PotionType.INVISIBILITY, PotionType.JUMP,
            PotionType.FIRE_RESISTANCE, PotionType.SPEED, PotionType.SLOWNESS, PotionType.WATER_BREATHING, PotionType.POISON, PotionType.REGEN,
            PotionType.STRENGTH, PotionType.WEAKNESS, PotionType.TURTLE_MASTER, PotionType.SLOW_FALLING);

    private static BiMap<PotionType, String> prefixed(String prefix, PotionType... types) {
        var out = ImmutableBiMap.<PotionType, String>builder();
        for (PotionType type : types) out.put(type, prefix + REGULAR.get(type));
        return out.build();
    }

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
        String name = (data.isUpgraded() ? STRONG : data.isExtended() ? LONG : REGULAR).get(data.getType());
        Preconditions.checkNotNull(name, "Unknown potion type from data " + data);
        return "minecraft:" + name;
    }

    /** potion 키 → PotionData. 없거나 모르는 키(데이터 팩·플러그인 물약)면 UNCRAFTABLE. */
    public static PotionData toBukkit(String key) {
        String name = key == null ? "" : key.startsWith("minecraft:") ? key.substring(10) : key;
        PotionType type = LONG.inverse().get(name);
        if (type != null) return new PotionData(type, true, false);
        type = STRONG.inverse().get(name);
        if (type != null) return new PotionData(type, false, true);
        return new PotionData(REGULAR.inverse().getOrDefault(name, PotionType.UNCRAFTABLE), false, false);
    }

    /** 아이콘 표시는 Paper 처럼 옮기지 않는다(입자 표시를 따라간다). */
    public static MobEffectInstance fromBukkit(PotionEffect effect) {
        return new MobEffectInstance(CraftPotionEffectType.bukkitToMinecraft(effect.getType()), effect.getDuration(), effect.getAmplifier(),
                effect.isAmbient(), effect.hasParticles());
    }

    public static PotionEffect toBukkit(MobEffectInstance effect) {
        return new PotionEffect(CraftPotionEffectType.minecraftToBukkit(effect.getEffect()), effect.getDuration(), effect.getAmplifier(),
                effect.isAmbient(), effect.isVisible());
    }

    public static boolean equals(MobEffect mobEffect, PotionEffectType type) { return CraftPotionEffectType.minecraftToBukkit(mobEffect).equals(type); }
}
