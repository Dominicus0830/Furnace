package org.bukkit.craftbukkit.potion;

import org.bukkit.NamespacedKey;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionEffectTypeCategory;

/**
 * Paper CraftPotionEffectType — 바닐라 상태 효과 종류 하나(T-264 P2d, 옛 PotionEffectType$Vanilla). 값은 minecraft:mob_effect 1.21.1 정의다.
 * Paper 생성자는 NMS MobEffect 를 받아 같게 만들 수 없으므로 Furnace 생성자는 패키지 전용이고 {@code PotionEffectTypes} 가 CraftAccess 로 만든다.
 */
public class CraftPotionEffectType extends PotionEffectType {

    private final int id;
    private final NamespacedKey key;
    private final PotionEffectTypeCategory category;
    private final boolean instant;
    private final String legacyName;

    CraftPotionEffectType(int id, NamespacedKey key, PotionEffectTypeCategory category, boolean instant, String legacyName) {
        this.id = id;
        this.key = key;
        this.category = category;
        this.instant = instant;
        this.legacyName = legacyName;
    }

    @Override
    public NamespacedKey getKey() { return key; }

    @Override
    public PotionEffect createEffect(int duration, int amplifier) { return new PotionEffect(this, instant ? 1 : duration, amplifier); }

    @Override
    public boolean isInstant() { return instant; }

    @Override
    public PotionEffectTypeCategory getCategory() { return category; }

    @Override
    public double getDurationModifier() { return 1.0D; }

    @Override
    public int getId() { return id; }

    @Override
    public String getName() { return legacyName != null ? legacyName : key.toString(); }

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
