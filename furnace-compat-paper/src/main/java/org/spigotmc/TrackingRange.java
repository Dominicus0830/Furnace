package org.spigotmc;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** Spigot 엔티티 종류마다 보이는 거리(spigot.yml entity-tracking-range). 종류 가르기와 차례는 Paper 1.20.1 과 같다. */
public class TrackingRange {

    public TrackingRange() {}

    /** 이 엔티티가 보이는 거리(칸). 바닐라 거리가 0 이면 그대로 0. */
    public static int getEntityTrackingRange(Entity entity, int defaultRange) {
        if (defaultRange == 0) return defaultRange;
        SpigotWorldConfig config = entity.level().spigotConfig;
        if (entity instanceof ServerPlayer) return config.playerTrackingRange;
        TrackingRangeType type = byActivation(entity);
        if (type == TrackingRangeType.MONSTER) return config.monsterTrackingRange;
        if (type == TrackingRangeType.ANIMAL) return config.animalTrackingRange;
        if (isMisc(entity)) return config.miscTrackingRange;
        if (entity instanceof net.minecraft.world.entity.Display) return config.displayTrackingRange;
        if (entity instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) return entity.level().getWorld().getViewDistance();
        return config.otherTrackingRange;
    }

    public static TrackingRangeType getTrackingRangeType(Entity entity) {
        if (entity instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) return TrackingRangeType.ENDERDRAGON;
        if (entity instanceof ServerPlayer) return TrackingRangeType.PLAYER;
        TrackingRangeType type = byActivation(entity);
        if (type != null) return type;
        if (isMisc(entity)) return TrackingRangeType.MISC;
        return entity instanceof net.minecraft.world.entity.Display ? TrackingRangeType.DISPLAY : TrackingRangeType.OTHER;
    }

    /** 활성 범위 종류로 갈리는 둘(괴물 셋, 동물 셋). 나머지는 null. */
    private static TrackingRangeType byActivation(Entity e) {
        return switch (ActivationRange.initializeEntityActivationType(e)) {
            case RAIDER, MONSTER, FLYING_MONSTER -> TrackingRangeType.MONSTER;
            case WATER, VILLAGER, ANIMAL -> TrackingRangeType.ANIMAL;
            case MISC -> null;
        };
    }

    private static boolean isMisc(Entity e) {
        return e instanceof net.minecraft.world.entity.decoration.ItemFrame || e instanceof net.minecraft.world.entity.decoration.Painting
                || e instanceof net.minecraft.world.entity.item.ItemEntity || e instanceof net.minecraft.world.entity.ExperienceOrb;
    }

    public enum TrackingRangeType { PLAYER, ANIMAL, MONSTER, MISC, OTHER, ENDERDRAGON, DISPLAY }
}
