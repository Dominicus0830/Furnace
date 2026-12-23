package org.domi.furnace.compat.paper;

import org.bukkit.entity.*;

/** Paper CraftLivingEntity#launchProjectile 이 Bukkit 형을 고르는 순서 그대로, Furnace 의 투사체 종류 이름으로 바꾼다. */
public final class ProjectileKinds {

    private ProjectileKinds() {}

    /** 쏠 수 없는 형이면 null. */
    public static String of(Class<? extends Projectile> type) {
        if (Snowball.class.isAssignableFrom(type)) return "snowball";
        if (Egg.class.isAssignableFrom(type)) return "egg";
        if (EnderPearl.class.isAssignableFrom(type)) return "ender_pearl";
        if (AbstractArrow.class.isAssignableFrom(type)) {
            if (TippedArrow.class.isAssignableFrom(type)) return "tipped_arrow";
            if (SpectralArrow.class.isAssignableFrom(type)) return "spectral_arrow";
            return Trident.class.isAssignableFrom(type) ? "trident" : "arrow";
        }
        if (ThrownPotion.class.isAssignableFrom(type)) return LingeringPotion.class.isAssignableFrom(type) ? "lingering_potion" : "splash_potion";
        if (ThrownExpBottle.class.isAssignableFrom(type)) return "experience_bottle";
        if (FishHook.class.isAssignableFrom(type)) return "fishing_bobber";   // 플레이어가 아니면 서버가 null
        if (Fireball.class.isAssignableFrom(type)) {
            if (SmallFireball.class.isAssignableFrom(type)) return "small_fireball";
            if (WitherSkull.class.isAssignableFrom(type)) return "wither_skull";
            if (DragonFireball.class.isAssignableFrom(type)) return "dragon_fireball";
            if (AbstractWindCharge.class.isAssignableFrom(type)) return BreezeWindCharge.class.isAssignableFrom(type) ? "breeze_wind_charge" : "wind_charge";
            return "fireball";
        }
        if (LlamaSpit.class.isAssignableFrom(type)) return "llama_spit";
        if (ShulkerBullet.class.isAssignableFrom(type)) return "shulker_bullet";
        return Firework.class.isAssignableFrom(type) ? "firework_rocket" : null;
    }
}
