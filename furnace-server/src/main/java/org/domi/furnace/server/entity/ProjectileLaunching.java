package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.ChunkLevel;

/** Paper CraftLivingEntity#launchProjectile: 종류마다 다른 생성자·시작 위치·속도. 월드에 넣기는 부른 쪽이 한다. */
public final class ProjectileLaunching {

    private ProjectileLaunching() {}

    /**
     * kind 는 엔티티 종류 이름(네임스페이스 없이). 화살 중 tipped_arrow 는 물 물약 화살, 물약은 splash_potion·lingering_potion 이다.
     * 낚시찌를 플레이어가 아닌 것이 쏘거나 모르는 종류면 null.
     */
    public static Projectile create(ChunkLevel level, Targetable shooter, String kind) {
        Player p = shooter instanceof Player pl ? pl : null;
        LivingEntity living = shooter instanceof LivingEntity le ? le : null;
        if (p == null && living == null) throw new IllegalArgumentException("not a living shooter: " + shooter);
        float yaw = p != null ? p.yaw() : living.yRot();
        float pitch = p != null ? p.pitch() : living.xRot();
        float headYaw = p != null ? p.headYaw() : living.yHeadRot();
        double[] moved = p != null ? p.knownMovement() : new double[] {living.vx(), living.vy(), living.vz()};
        boolean ground = p != null ? p.onGround() : living.onGround();

        switch (kind) {
            case "snowball", "egg", "ender_pearl", "splash_potion", "lingering_potion", "experience_bottle" -> {
                ThrowableProjectile t = switch (kind) {
                    case "snowball" -> new Snowball(level, level.nextEntityId());
                    case "egg" -> new ThrownEgg(level, level.nextEntityId());
                    case "ender_pearl" -> new ThrownEnderpearl(level, level.nextEntityId());
                    case "experience_bottle" -> new ThrownExperienceBottle(level, level.nextEntityId());
                    case "splash_potion" -> new ThrownPotion.Splash(level, level.nextEntityId());
                    default -> new ThrownPotion.Lingering(level, level.nextEntityId());
                };
                t.startAt(shooter);
                float zOffset = 0.0F, power = 1.5F;
                if (kind.endsWith("potion")) {
                    t.setItem(PaperSpawnEntities.stack(kind));
                    zOffset = -20.0F;
                    power = 0.5F;
                } else if (kind.equals("experience_bottle")) {
                    zOffset = -20.0F;
                    power = 0.7F;
                }
                t.shootFromRotation(pitch, yaw, zOffset, power, 1.0F, moved, ground);
                return t;
            }
            case "arrow", "tipped_arrow", "spectral_arrow", "trident" -> {
                AbstractArrow a;
                if (kind.equals("trident")) {
                    a = new ThrownTrident(level, level.nextEntityId(), shooter, PaperSpawnEntities.stack("trident"));
                } else {
                    a = RangedWeapons.createArrow(level, shooter, shooter.x(), shooter.eyeY() - 0.1F, shooter.z(),
                            PaperSpawnEntities.stack(kind.equals("spectral_arrow") ? "spectral_arrow" : "arrow"), null);
                    if (kind.equals("tipped_arrow")) ((Arrow) a).setPotionContents("minecraft:water", java.util.List.of(), null);
                }
                a.shootFromRotation(pitch, yaw, 0.0F, kind.equals("trident") ? 2.5F : 3.0F, 1.0F, moved, ground);
                return a;
            }
            case "fishing_bobber" -> {
                return p == null ? null : new FishingHook(p, level, level.nextEntityId(), 0, 0);
            }
            default -> {}
        }

        // 아래는 눈 위치에서 머리 방향으로(Paper getEyeLocation)
        double x = shooter.x(), y = shooter.eyeY(), z = shooter.z();
        double[] dir = direction(headYaw, pitch);
        switch (kind) {
            case "fireball", "small_fireball", "wither_skull", "dragon_fireball", "wind_charge", "breeze_wind_charge" -> {
                AbstractHurtingProjectile h = switch (kind) {
                    case "small_fireball" -> new SmallFireball(level, level.nextEntityId());
                    case "wither_skull" -> new WitherSkull(level, level.nextEntityId());
                    case "dragon_fireball" -> new DragonFireball(level, level.nextEntityId());
                    case "wind_charge" -> new WindCharge(level, level.nextEntityId());
                    case "breeze_wind_charge" -> new BreezeWindCharge(level, level.nextEntityId());
                    default -> new LargeFireball(level, level.nextEntityId());
                };
                h.setOwner(shooter);
                if (h instanceof AbstractWindCharge) {
                    h.shootFromRotation(pitch, yaw, 0.0F, 1.5F, 1.0F, moved, ground);
                } else {
                    h.assignDirectionalMovement(dir[0] * 10, dir[1] * 10, dir[2] * 10, 0.1);
                }
                h.moveTo(x, y, z, headYaw, pitch);
                return h;
            }
            case "llama_spit" -> {
                LlamaSpit spit = new LlamaSpit(level, level.nextEntityId());
                spit.setOwner(shooter);
                spit.shoot(dir[0], dir[1], dir[2], 1.5F, 10.0F);
                spit.moveTo(x, y, z, headYaw, pitch);
                return spit;
            }
            case "shulker_bullet" -> {
                ShulkerBullet b = new ShulkerBullet(level, level.nextEntityId(), shooter, null, -1);
                b.moveTo(x, y, z, headYaw, pitch);
                return b;
            }
            case "firework_rocket" -> {
                var rocket = new FireworkRocketEntity(level, level.nextEntityId(), shooter, x, y - 0.15F, z, PaperSpawnEntities.stack("firework_rocket"));
                rocket.setShotAtAngle(true);
                float[] view = RangedWeapons.viewVector(pitch, headYaw);   // 바닐라 getViewVector 는 머리 방향
                rocket.shoot(view[0], view[1], view[2], 1.6F, 1.0F);
                return rocket;
            }
            default -> {
                return null;
            }
        }
    }

    /** Bukkit Location#getDirection. */
    private static double[] direction(float yaw, float pitch) {
        double xz = Math.cos(Math.toRadians(pitch));
        return new double[] {-xz * Math.sin(Math.toRadians(yaw)), -Math.sin(Math.toRadians(pitch)), xz * Math.cos(Math.toRadians(yaw))};
    }
}
