package org.bukkit.projectiles;

import java.util.function.Consumer;
import org.bukkit.entity.Projectile;
import org.bukkit.util.Vector;

/** 투사체를 쏠 수 있는 것(살아 있는 엔티티·발사기). */
public interface ProjectileSource {

    default <T extends Projectile> T launchProjectile(Class<? extends T> projectile) { return launchProjectile(projectile, null); }

    default <T extends Projectile> T launchProjectile(Class<? extends T> projectile, Vector velocity) { return launchProjectile(projectile, velocity, null); }

    /** Paper: 만든 투사체를 세계에 넣기 전에 function 으로 다듬는다. */
    <T extends Projectile> T launchProjectile(Class<? extends T> projectile, Vector velocity, Consumer<? super T> function);
}
