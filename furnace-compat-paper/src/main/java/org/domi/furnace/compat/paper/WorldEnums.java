package org.domi.furnace.compat.paper;

import org.bukkit.World;

/**
 * CraftWorld 가 쓰는 열거형 바꾸기 표. CraftWorld 안에 두면 enum switch 가 만드는 합성 클래스가 {@code CraftWorld$1} 이 되어
 * Paper 의 같은 번호 클래스(바이옴 제공자)와 겹치므로 밖에 둔다.
 */
@SuppressWarnings("removal")
public final class WorldEnums {

    private WorldEnums() {}

    public static World.Environment environment(org.domi.furnace.api.world.WorldEnvironment env) {
        return switch (env) {
            case NORMAL -> World.Environment.NORMAL;
            case NETHER -> World.Environment.NETHER;
            case THE_END -> World.Environment.THE_END;
            case CUSTOM -> World.Environment.CUSTOM;   // 데이터 팩이 더한 차원(loadWorld0 의 dimension -999)
        };
    }

    public static org.domi.furnace.api.world.FluidPick fluidPick(org.bukkit.FluidCollisionMode mode) {
        return switch (mode) {
            case ALWAYS -> org.domi.furnace.api.world.FluidPick.ANY;
            case SOURCE_ONLY -> org.domi.furnace.api.world.FluidPick.SOURCE_ONLY;
            case NEVER -> org.domi.furnace.api.world.FluidPick.NONE;
        };
    }

    public static org.domi.furnace.api.worldgen.SpawnCategory spawnCategory(org.bukkit.entity.SpawnCategory c) {
        return switch (c) {
            case MONSTER -> org.domi.furnace.api.worldgen.SpawnCategory.MONSTER;
            case ANIMAL -> org.domi.furnace.api.worldgen.SpawnCategory.CREATURE;
            case WATER_ANIMAL -> org.domi.furnace.api.worldgen.SpawnCategory.WATER_CREATURE;
            case WATER_AMBIENT -> org.domi.furnace.api.worldgen.SpawnCategory.WATER_AMBIENT;
            case WATER_UNDERGROUND_CREATURE -> org.domi.furnace.api.worldgen.SpawnCategory.UNDERGROUND_WATER_CREATURE;
            case AMBIENT -> org.domi.furnace.api.worldgen.SpawnCategory.AMBIENT;
            case AXOLOTL -> org.domi.furnace.api.worldgen.SpawnCategory.AXOLOTLS;
            default -> throw new IllegalArgumentException("SpawnCategory." + c + " are not supported");
        };
    }

    public static String treeFeature(org.bukkit.TreeType type) {
        return switch (type) {
            case BIG_TREE -> "minecraft:fancy_oak";
            case BIRCH -> "minecraft:birch";
            case REDWOOD -> "minecraft:spruce";
            case TALL_REDWOOD -> "minecraft:pine";
            case JUNGLE -> "minecraft:mega_jungle_tree";
            case SMALL_JUNGLE -> "minecraft:jungle_tree_no_vine";
            case COCOA_TREE -> "minecraft:jungle_tree";
            case JUNGLE_BUSH -> "minecraft:jungle_bush";
            case RED_MUSHROOM -> "minecraft:huge_red_mushroom";
            case BROWN_MUSHROOM -> "minecraft:huge_brown_mushroom";
            case SWAMP -> "minecraft:swamp_oak";
            case ACACIA -> "minecraft:acacia";
            case DARK_OAK -> "minecraft:dark_oak";
            case MEGA_REDWOOD -> "minecraft:mega_spruce";
            case TALL_BIRCH -> "minecraft:super_birch_bees_0002";
            case CHORUS_PLANT -> null;
            case CRIMSON_FUNGUS -> "minecraft:crimson_fungus_planted";
            case WARPED_FUNGUS -> "minecraft:warped_fungus_planted";
            case AZALEA -> "minecraft:azalea_tree";
            case MANGROVE -> "minecraft:mangrove";
            case TALL_MANGROVE -> "minecraft:tall_mangrove";
            case CHERRY -> "minecraft:cherry";
            case TREE -> "minecraft:oak";
        };
    }

    public static org.bukkit.HeightMap heightMap(com.destroystokyo.paper.HeightmapType type) {
        return switch (type) {
            case ANY -> org.bukkit.HeightMap.WORLD_SURFACE;
            case SOLID -> org.bukkit.HeightMap.OCEAN_FLOOR;
            case SOLID_OR_LIQUID -> org.bukkit.HeightMap.MOTION_BLOCKING;
            case SOLID_OR_LIQUID_NO_LEAVES -> org.bukkit.HeightMap.MOTION_BLOCKING_NO_LEAVES;
            case LIGHT_BLOCKING -> throw new UnsupportedOperationException();
        };
    }
}
