// 이 파일은 tools/compat/gen-paper-registry-keys.py 가 만든다 — 손으로 고치지 않는다.
// Paper API 1.21.3 MobEffectKeys: 레지스트리 항목마다 키 상수 하나(이름 = 키 대문자).
package io.papermc.paper.registry.keys;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import net.kyori.adventure.key.Key;

public final class MobEffectKeys {

    public static final TypedKey<org.bukkit.potion.PotionEffectType> ABSORPTION = create(Key.key("absorption"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> BAD_OMEN = create(Key.key("bad_omen"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> BLINDNESS = create(Key.key("blindness"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> CONDUIT_POWER = create(Key.key("conduit_power"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> DARKNESS = create(Key.key("darkness"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> DOLPHINS_GRACE = create(Key.key("dolphins_grace"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> FIRE_RESISTANCE = create(Key.key("fire_resistance"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> GLOWING = create(Key.key("glowing"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> HASTE = create(Key.key("haste"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> HEALTH_BOOST = create(Key.key("health_boost"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> HERO_OF_THE_VILLAGE = create(Key.key("hero_of_the_village"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> HUNGER = create(Key.key("hunger"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> INFESTED = create(Key.key("infested"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> INSTANT_DAMAGE = create(Key.key("instant_damage"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> INSTANT_HEALTH = create(Key.key("instant_health"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> INVISIBILITY = create(Key.key("invisibility"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> JUMP_BOOST = create(Key.key("jump_boost"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> LEVITATION = create(Key.key("levitation"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> LUCK = create(Key.key("luck"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> MINING_FATIGUE = create(Key.key("mining_fatigue"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> NAUSEA = create(Key.key("nausea"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> NIGHT_VISION = create(Key.key("night_vision"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> OOZING = create(Key.key("oozing"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> POISON = create(Key.key("poison"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> RAID_OMEN = create(Key.key("raid_omen"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> REGENERATION = create(Key.key("regeneration"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> RESISTANCE = create(Key.key("resistance"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> SATURATION = create(Key.key("saturation"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> SLOW_FALLING = create(Key.key("slow_falling"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> SLOWNESS = create(Key.key("slowness"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> SPEED = create(Key.key("speed"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> STRENGTH = create(Key.key("strength"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> TRIAL_OMEN = create(Key.key("trial_omen"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> UNLUCK = create(Key.key("unluck"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> WATER_BREATHING = create(Key.key("water_breathing"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> WEAKNESS = create(Key.key("weakness"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> WEAVING = create(Key.key("weaving"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> WIND_CHARGED = create(Key.key("wind_charged"));
    public static final TypedKey<org.bukkit.potion.PotionEffectType> WITHER = create(Key.key("wither"));

    private static TypedKey<org.bukkit.potion.PotionEffectType> create(final Key key) {
        return TypedKey.create(RegistryKey.MOB_EFFECT, key);
    }

    private MobEffectKeys() {
    }
}
