package org.spigotmc;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.nms.gen.FieldRedirects;

/**
 * Spigot 엔티티 활성 범위(플레이어에게서 먼 엔티티의 틱을 줄인다). 종류 가르기는 Paper 1.20.1 과 같고, 틱마다 활성을 표시하는 일은 서버가 한다
 * (furnace-server 의 {@code EntityActivation}) — 여기서는 그 표시를 읽는다.
 */
public class ActivationRange {

    public ActivationRange() {}

    public enum ActivationType { WATER, FLYING_MONSTER, VILLAGER, MONSTER, ANIMAL, RAIDER, MISC }

    public static ActivationType initializeEntityActivationType(Entity entity) {
        if (entity instanceof net.minecraft.world.entity.animal.WaterAnimal) return ActivationType.WATER;
        if (entity instanceof net.minecraft.world.entity.npc.Villager) return ActivationType.VILLAGER;
        if (entity instanceof net.minecraft.world.entity.FlyingMob && entity instanceof Enemy) return ActivationType.FLYING_MONSTER;
        if (entity instanceof net.minecraft.world.entity.raid.Raider) return ActivationType.RAIDER;
        if (entity instanceof Enemy) return ActivationType.MONSTER;
        if (entity instanceof net.minecraft.world.entity.PathfinderMob || entity instanceof net.minecraft.world.entity.ambient.AmbientCreature) return ActivationType.ANIMAL;
        return ActivationType.MISC;
    }

    /** 거리와 상관없이 늘 활성인가: 그 종류의 범위가 0 이하이거나, 늘 움직여야 하는 종류. */
    public static boolean initializeEntityActivationState(Entity entity, SpigotWorldConfig config) {
        int range = switch (initializeEntityActivationType(entity)) {
            case MISC -> config.miscActivationRange;
            case RAIDER -> config.raiderActivationRange;
            case ANIMAL -> config.animalActivationRange;
            case MONSTER -> config.monsterActivationRange;
            case VILLAGER -> config.villagerActivationRange;
            case WATER -> config.waterActivationRange;
            case FLYING_MONSTER -> config.flyingMonsterActivationRange;
        };
        return range <= 0
                || entity instanceof net.minecraft.world.entity.projectile.EyeOfEnder
                || entity instanceof net.minecraft.world.entity.player.Player
                || entity instanceof net.minecraft.world.entity.projectile.ThrowableProjectile
                || entity instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon
                || entity instanceof net.minecraft.world.entity.boss.EnderDragonPart
                || entity instanceof net.minecraft.world.entity.boss.wither.WitherBoss
                || entity instanceof net.minecraft.world.entity.projectile.AbstractHurtingProjectile
                || entity instanceof net.minecraft.world.entity.LightningBolt
                || entity instanceof net.minecraft.world.entity.item.PrimedTnt
                || entity instanceof net.minecraft.world.entity.item.FallingBlockEntity
                || entity instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal
                || entity instanceof net.minecraft.world.entity.projectile.FireworkRocketEntity
                || entity instanceof net.minecraft.world.entity.projectile.ThrownTrident;
    }

    /** 플레이어 둘레의 엔티티를 활성으로 표시한다. Furnace 는 region 틱마다 스스로 하므로 부르지 않아도 되고, 불러도 할 일이 없다. */
    public static void activateEntities(Level world) {}

    public static int checkEntityImmunities(Entity entity) {
        throw new UnsupportedNmsCall("ActivationRange.checkEntityImmunities", "the region decides immunities inside its own tick; read Entity.activatedTick instead");
    }

    /** 지금 제 틱을 도는가. 서버가 적어 둔 표시만 읽는다(Paper 는 물을 때 비활성 엔티티의 면역도 새로 본다). */
    public static boolean checkIfActive(Entity entity) {
        return entity instanceof net.minecraft.world.entity.projectile.FireworkRocketEntity
                || org.domi.furnace.compat.nms.NmsEntityFields.entityDefaultActivationState(entity)
                || FieldRedirects.get$Entity$tickCount(entity) < 10 * 20 || !entity.isAlive()
                || FieldRedirects.get$Entity$isInsidePortal(entity) || FieldRedirects.get$Entity$portalCooldown(entity) > 0
                || entity.getBukkitEntity() instanceof org.bukkit.entity.Mob mob && mob.isLeashed() && mob.getLeashHolder() instanceof org.bukkit.entity.Player
                || org.domi.furnace.compat.nms.NmsEntityFields.entityTemporarilyActive(entity)
                || org.domi.furnace.compat.nms.NmsEntityFields.entityActivatedTick(entity) >= MinecraftServer.currentTick;
    }
}
