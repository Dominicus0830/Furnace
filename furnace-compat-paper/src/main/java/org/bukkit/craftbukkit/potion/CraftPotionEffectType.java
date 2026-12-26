package org.bukkit.craftbukkit.potion;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Color;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Paper CraftPotionEffectType — 바닐라 1.20.1 상태 효과 하나. 값은 MobEffects 정의다.
 * Paper 생성자는 NMS MobEffect 를 받아 같게 만들 수 없으므로 Furnace 생성자는 패키지 전용이다.
 */
public class CraftPotionEffectType extends PotionEffectType {

    private record Modifier(Attribute attribute, String uuid, double amount, AttributeModifier.Operation operation) {}

    /** 번호·키·분류·즉시 여부·옛 이름·속성 수정치. */
    private enum Vanilla {
        speed(Category.BENEFICIAL, "SPEED", new Modifier(Attribute.GENERIC_MOVEMENT_SPEED, "91AEAA56-376B-4498-935B-2F7F68070635", 0.20000000298023224D, AttributeModifier.Operation.MULTIPLY_SCALAR_1)),
        slowness(Category.HARMFUL, "SLOW", new Modifier(Attribute.GENERIC_MOVEMENT_SPEED, "7107DE5E-7CE8-4030-940E-514C1F160890", -0.15000000596046448D, AttributeModifier.Operation.MULTIPLY_SCALAR_1)),
        haste(Category.BENEFICIAL, "FAST_DIGGING", new Modifier(Attribute.GENERIC_ATTACK_SPEED, "AF8B6E3F-3328-4C0A-AA36-5BA2BB9DBEF3", 0.10000000149011612D, AttributeModifier.Operation.MULTIPLY_SCALAR_1)),
        mining_fatigue(Category.HARMFUL, "SLOW_DIGGING", new Modifier(Attribute.GENERIC_ATTACK_SPEED, "55FCED67-E92A-486E-9800-B47F202C4386", -0.10000000149011612D, AttributeModifier.Operation.MULTIPLY_SCALAR_1)),
        strength(Category.BENEFICIAL, "INCREASE_DAMAGE", new Modifier(Attribute.GENERIC_ATTACK_DAMAGE, "648D7064-6A60-4F59-8ABE-C2C23A6DD7A9", 3.0D, AttributeModifier.Operation.ADD_NUMBER)),
        instant_health(Category.BENEFICIAL, "HEAL", null),
        instant_damage(Category.HARMFUL, "HARM", null),
        jump_boost(Category.BENEFICIAL, "JUMP", null),
        nausea(Category.HARMFUL, "CONFUSION", null),
        regeneration(Category.BENEFICIAL, "REGENERATION", null),
        resistance(Category.BENEFICIAL, "DAMAGE_RESISTANCE", null),
        fire_resistance(Category.BENEFICIAL, "FIRE_RESISTANCE", null),
        water_breathing(Category.BENEFICIAL, "WATER_BREATHING", null),
        invisibility(Category.BENEFICIAL, "INVISIBILITY", null),
        blindness(Category.HARMFUL, "BLINDNESS", null),
        night_vision(Category.BENEFICIAL, "NIGHT_VISION", null),
        hunger(Category.HARMFUL, "HUNGER", null),
        weakness(Category.HARMFUL, "WEAKNESS", new Modifier(Attribute.GENERIC_ATTACK_DAMAGE, "22653B89-116E-49DC-9B6B-9971489B5BE5", -4.0D, AttributeModifier.Operation.ADD_NUMBER)),
        poison(Category.HARMFUL, "POISON", null),
        wither(Category.HARMFUL, "WITHER", null),
        health_boost(Category.BENEFICIAL, "HEALTH_BOOST", new Modifier(Attribute.GENERIC_MAX_HEALTH, "5D6F0BA2-1186-46AC-B896-C61C5CEE99CC", 4.0D, AttributeModifier.Operation.ADD_NUMBER)),
        absorption(Category.BENEFICIAL, "ABSORPTION", null),
        saturation(Category.BENEFICIAL, "SATURATION", null),
        glowing(Category.NEUTRAL, "GLOWING", null),
        levitation(Category.HARMFUL, "LEVITATION", null),
        luck(Category.BENEFICIAL, "LUCK", new Modifier(Attribute.GENERIC_LUCK, "03C3C89D-7037-4B42-869F-B146BCB64D2E", 1.0D, AttributeModifier.Operation.ADD_NUMBER)),
        unluck(Category.HARMFUL, "UNLUCK", new Modifier(Attribute.GENERIC_LUCK, "CC5AF142-2BD2-4215-B636-2605AED11727", -1.0D, AttributeModifier.Operation.ADD_NUMBER)),
        slow_falling(Category.BENEFICIAL, "SLOW_FALLING", null),
        conduit_power(Category.BENEFICIAL, "CONDUIT_POWER", null),
        dolphins_grace(Category.BENEFICIAL, "DOLPHINS_GRACE", null),
        bad_omen(Category.NEUTRAL, "BAD_OMEN", null),
        hero_of_the_village(Category.BENEFICIAL, "HERO_OF_THE_VILLAGE", null),
        darkness(Category.HARMFUL, "DARKNESS", null);

        final Category category;
        final String legacyName;
        final Modifier modifier;

        Vanilla(Category category, String legacyName, Modifier modifier) {
            this.category = category;
            this.legacyName = legacyName;
            this.modifier = modifier;
        }
    }

    private final Vanilla vanilla;

    private CraftPotionEffectType(Vanilla vanilla) {
        super(vanilla.ordinal() + 1, NamespacedKey.minecraft(vanilla.name()));
        this.vanilla = vanilla;
    }

    /** PotionEffectType 의 정적 초기화가 한 번 부른다. */
    public static void registerVanilla() {
        for (Vanilla v : Vanilla.values()) PotionEffectType.registerPotionEffectType(new CraftPotionEffectType(v));
    }

    private boolean instant() { return vanilla == Vanilla.instant_health || vanilla == Vanilla.instant_damage || vanilla == Vanilla.saturation; }

    @Override
    public PotionEffect createEffect(int duration, int amplifier) { return new PotionEffect(this, instant() ? 1 : duration, amplifier); }

    @Override
    public boolean isInstant() { return instant(); }

    @Override
    public double getDurationModifier() { return 1.0D; }

    @Override
    public String getName() { return vanilla.legacyName; }

    @Override
    public Color getColor() {
        int rgb = org.domi.furnace.compat.paper.Compat.furnace().gameRegistries().mobEffectColor(getKey().toString());
        com.google.common.base.Preconditions.checkState(rgb >= 0, "Unknown effect color for %s", getKey());
        return Color.fromRGB(rgb);
    }

    @Override
    public Map<Attribute, AttributeModifier> getEffectAttributes() {
        Map<Attribute, AttributeModifier> out = new LinkedHashMap<>();
        Modifier m = vanilla.modifier;
        if (m != null) out.put(m.attribute(), new AttributeModifier(UUID.fromString(m.uuid()), translationKey(), m.amount(), m.operation()));
        return out;
    }

    @Override
    public double getAttributeModifierAmount(Attribute attribute, int effectAmplifier) {
        com.google.common.base.Preconditions.checkArgument(effectAmplifier >= 0, "effectAmplifier must be greater than or equal to 0");
        Modifier m = vanilla.modifier;
        com.google.common.base.Preconditions.checkArgument(m != null && m.attribute() == attribute, attribute + " is not present on " + getKey());
        return m.amount() * (effectAmplifier + 1);
    }

    @Override
    public Category getEffectCategory() { return vanilla.category; }

    @Override
    public String translationKey() { return "effect.minecraft." + vanilla.name(); }

    @Override
    public String toString() { return "CraftPotionEffectType[" + getKey() + "]"; }

    /** Paper getHandle — 같은 키의 NMS 상태 효과(변환 가족 U, T-264 P4). 서버 레지스트리가 서야 찾을 수 있어 처음 부를 때 찾아 둔다. */
    public net.minecraft.world.effect.MobEffect getHandle() {
        net.minecraft.world.effect.MobEffect h = handle;
        if (h == null) {
            handle = h = (net.minecraft.world.effect.MobEffect) org.domi.furnace.compat.nms.CraftConvert.bukkitToMinecraft(this,
                    net.minecraft.core.registries.Registries.MOB_EFFECT, "org.bukkit.craftbukkit.potion.CraftPotionEffectType#getHandle()Lnet/minecraft/world/effect/MobEffect;");
        }
        return h;
    }

    private volatile net.minecraft.world.effect.MobEffect handle;

    private static final String WHERE = "org.bukkit.craftbukkit.potion.CraftPotionEffectType";

    /** Paper: 홀더의 값을 Bukkit 효과 종류로. */
    public static PotionEffectType minecraftHolderToBukkit(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> minecraft) {
        return minecraftToBukkit(minecraft.value());
    }

    public static PotionEffectType minecraftToBukkit(net.minecraft.world.effect.MobEffect minecraft) {
        return (PotionEffectType) org.domi.furnace.compat.nms.CraftConvert.minecraftToBukkit(minecraft,
                net.minecraft.core.registries.Registries.MOB_EFFECT, PotionEffectType.class, true, WHERE + "#minecraftToBukkit");
    }

    public static net.minecraft.world.effect.MobEffect bukkitToMinecraft(PotionEffectType bukkit) {
        return (net.minecraft.world.effect.MobEffect) org.domi.furnace.compat.nms.CraftConvert.bukkitToMinecraft(bukkit,
                net.minecraft.core.registries.Registries.MOB_EFFECT, WHERE + "#bukkitToMinecraft");
    }

    @SuppressWarnings("unchecked")
    public static net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> bukkitToMinecraftHolder(PotionEffectType bukkit) {
        return (net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>) org.domi.furnace.compat.nms.CraftConvert.bukkitToMinecraftHolder(bukkit,
                net.minecraft.core.registries.Registries.MOB_EFFECT,
                ", this can happen if a plugin creates its own registry entry with out properly registering it.", WHERE + "#bukkitToMinecraftHolder");
    }
}
