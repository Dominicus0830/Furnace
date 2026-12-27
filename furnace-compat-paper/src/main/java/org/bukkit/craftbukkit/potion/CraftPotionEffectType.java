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
import org.domi.furnace.compat.paper.VanillaEffect;

/**
 * Paper CraftPotionEffectType — 바닐라 1.20.1 상태 효과 하나. 값은 MobEffects 정의다.
 * Paper 생성자는 NMS MobEffect 를 받아 같게 만들 수 없으므로 Furnace 생성자는 패키지 전용이다.
 */
public class CraftPotionEffectType extends PotionEffectType {

    private final VanillaEffect vanilla;

    private CraftPotionEffectType(VanillaEffect vanilla) {
        super(vanilla.ordinal() + 1, NamespacedKey.minecraft(vanilla.name()));
        this.vanilla = vanilla;
    }

    /** PotionEffectType 의 정적 초기화가 한 번 부른다. */
    public static void registerVanilla() {
        for (VanillaEffect v : VanillaEffect.values()) PotionEffectType.registerPotionEffectType(new CraftPotionEffectType(v));
    }

    private boolean instant() { return vanilla == VanillaEffect.instant_health || vanilla == VanillaEffect.instant_damage || vanilla == VanillaEffect.saturation; }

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
        VanillaEffect.Modifier m = vanilla.modifier;
        if (m != null) out.put(m.attribute(), new AttributeModifier(UUID.fromString(m.uuid()), translationKey(), m.amount(), m.operation()));
        return out;
    }

    @Override
    public double getAttributeModifierAmount(Attribute attribute, int effectAmplifier) {
        com.google.common.base.Preconditions.checkArgument(effectAmplifier >= 0, "effectAmplifier must be greater than or equal to 0");
        VanillaEffect.Modifier m = vanilla.modifier;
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
