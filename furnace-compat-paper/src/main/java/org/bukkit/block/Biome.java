// 이 파일은 tools/compat/gen-bukkit-values.py 가 만든다 — 손으로 고치지 않는다.
// worldgen/biome 1.21.3 의 66 종(CUSTOM 과 winter_drop 실험의 PALE_GARDEN 포함).
package org.bukkit.block;

public interface Biome extends org.bukkit.util.OldEnum<Biome>, org.bukkit.Keyed, net.kyori.adventure.translation.Translatable {

    Biome OCEAN = org.bukkit.craftbukkit.block.CraftBiome.create("ocean");
    Biome PLAINS = org.bukkit.craftbukkit.block.CraftBiome.create("plains");
    Biome DESERT = org.bukkit.craftbukkit.block.CraftBiome.create("desert");
    Biome WINDSWEPT_HILLS = org.bukkit.craftbukkit.block.CraftBiome.create("windswept_hills");
    Biome FOREST = org.bukkit.craftbukkit.block.CraftBiome.create("forest");
    Biome TAIGA = org.bukkit.craftbukkit.block.CraftBiome.create("taiga");
    Biome SWAMP = org.bukkit.craftbukkit.block.CraftBiome.create("swamp");
    Biome MANGROVE_SWAMP = org.bukkit.craftbukkit.block.CraftBiome.create("mangrove_swamp");
    Biome RIVER = org.bukkit.craftbukkit.block.CraftBiome.create("river");
    Biome NETHER_WASTES = org.bukkit.craftbukkit.block.CraftBiome.create("nether_wastes");
    Biome THE_END = org.bukkit.craftbukkit.block.CraftBiome.create("the_end");
    Biome FROZEN_OCEAN = org.bukkit.craftbukkit.block.CraftBiome.create("frozen_ocean");
    Biome FROZEN_RIVER = org.bukkit.craftbukkit.block.CraftBiome.create("frozen_river");
    Biome SNOWY_PLAINS = org.bukkit.craftbukkit.block.CraftBiome.create("snowy_plains");
    Biome MUSHROOM_FIELDS = org.bukkit.craftbukkit.block.CraftBiome.create("mushroom_fields");
    Biome BEACH = org.bukkit.craftbukkit.block.CraftBiome.create("beach");
    Biome JUNGLE = org.bukkit.craftbukkit.block.CraftBiome.create("jungle");
    Biome SPARSE_JUNGLE = org.bukkit.craftbukkit.block.CraftBiome.create("sparse_jungle");
    Biome DEEP_OCEAN = org.bukkit.craftbukkit.block.CraftBiome.create("deep_ocean");
    Biome STONY_SHORE = org.bukkit.craftbukkit.block.CraftBiome.create("stony_shore");
    Biome SNOWY_BEACH = org.bukkit.craftbukkit.block.CraftBiome.create("snowy_beach");
    Biome BIRCH_FOREST = org.bukkit.craftbukkit.block.CraftBiome.create("birch_forest");
    Biome DARK_FOREST = org.bukkit.craftbukkit.block.CraftBiome.create("dark_forest");
    Biome SNOWY_TAIGA = org.bukkit.craftbukkit.block.CraftBiome.create("snowy_taiga");
    Biome OLD_GROWTH_PINE_TAIGA = org.bukkit.craftbukkit.block.CraftBiome.create("old_growth_pine_taiga");
    Biome WINDSWEPT_FOREST = org.bukkit.craftbukkit.block.CraftBiome.create("windswept_forest");
    Biome SAVANNA = org.bukkit.craftbukkit.block.CraftBiome.create("savanna");
    Biome SAVANNA_PLATEAU = org.bukkit.craftbukkit.block.CraftBiome.create("savanna_plateau");
    Biome BADLANDS = org.bukkit.craftbukkit.block.CraftBiome.create("badlands");
    Biome WOODED_BADLANDS = org.bukkit.craftbukkit.block.CraftBiome.create("wooded_badlands");
    Biome SMALL_END_ISLANDS = org.bukkit.craftbukkit.block.CraftBiome.create("small_end_islands");
    Biome END_MIDLANDS = org.bukkit.craftbukkit.block.CraftBiome.create("end_midlands");
    Biome END_HIGHLANDS = org.bukkit.craftbukkit.block.CraftBiome.create("end_highlands");
    Biome END_BARRENS = org.bukkit.craftbukkit.block.CraftBiome.create("end_barrens");
    Biome WARM_OCEAN = org.bukkit.craftbukkit.block.CraftBiome.create("warm_ocean");
    Biome LUKEWARM_OCEAN = org.bukkit.craftbukkit.block.CraftBiome.create("lukewarm_ocean");
    Biome COLD_OCEAN = org.bukkit.craftbukkit.block.CraftBiome.create("cold_ocean");
    Biome DEEP_LUKEWARM_OCEAN = org.bukkit.craftbukkit.block.CraftBiome.create("deep_lukewarm_ocean");
    Biome DEEP_COLD_OCEAN = org.bukkit.craftbukkit.block.CraftBiome.create("deep_cold_ocean");
    Biome DEEP_FROZEN_OCEAN = org.bukkit.craftbukkit.block.CraftBiome.create("deep_frozen_ocean");
    Biome THE_VOID = org.bukkit.craftbukkit.block.CraftBiome.create("the_void");
    Biome SUNFLOWER_PLAINS = org.bukkit.craftbukkit.block.CraftBiome.create("sunflower_plains");
    Biome WINDSWEPT_GRAVELLY_HILLS = org.bukkit.craftbukkit.block.CraftBiome.create("windswept_gravelly_hills");
    Biome FLOWER_FOREST = org.bukkit.craftbukkit.block.CraftBiome.create("flower_forest");
    Biome ICE_SPIKES = org.bukkit.craftbukkit.block.CraftBiome.create("ice_spikes");
    Biome OLD_GROWTH_BIRCH_FOREST = org.bukkit.craftbukkit.block.CraftBiome.create("old_growth_birch_forest");
    Biome OLD_GROWTH_SPRUCE_TAIGA = org.bukkit.craftbukkit.block.CraftBiome.create("old_growth_spruce_taiga");
    Biome WINDSWEPT_SAVANNA = org.bukkit.craftbukkit.block.CraftBiome.create("windswept_savanna");
    Biome ERODED_BADLANDS = org.bukkit.craftbukkit.block.CraftBiome.create("eroded_badlands");
    Biome BAMBOO_JUNGLE = org.bukkit.craftbukkit.block.CraftBiome.create("bamboo_jungle");
    Biome SOUL_SAND_VALLEY = org.bukkit.craftbukkit.block.CraftBiome.create("soul_sand_valley");
    Biome CRIMSON_FOREST = org.bukkit.craftbukkit.block.CraftBiome.create("crimson_forest");
    Biome WARPED_FOREST = org.bukkit.craftbukkit.block.CraftBiome.create("warped_forest");
    Biome BASALT_DELTAS = org.bukkit.craftbukkit.block.CraftBiome.create("basalt_deltas");
    Biome DRIPSTONE_CAVES = org.bukkit.craftbukkit.block.CraftBiome.create("dripstone_caves");
    Biome LUSH_CAVES = org.bukkit.craftbukkit.block.CraftBiome.create("lush_caves");
    Biome DEEP_DARK = org.bukkit.craftbukkit.block.CraftBiome.create("deep_dark");
    Biome MEADOW = org.bukkit.craftbukkit.block.CraftBiome.create("meadow");
    Biome GROVE = org.bukkit.craftbukkit.block.CraftBiome.create("grove");
    Biome SNOWY_SLOPES = org.bukkit.craftbukkit.block.CraftBiome.create("snowy_slopes");
    Biome FROZEN_PEAKS = org.bukkit.craftbukkit.block.CraftBiome.create("frozen_peaks");
    Biome JAGGED_PEAKS = org.bukkit.craftbukkit.block.CraftBiome.create("jagged_peaks");
    Biome STONY_PEAKS = org.bukkit.craftbukkit.block.CraftBiome.create("stony_peaks");
    Biome CHERRY_GROVE = org.bukkit.craftbukkit.block.CraftBiome.create("cherry_grove");
    Biome PALE_GARDEN = org.bukkit.craftbukkit.block.CraftBiome.create("pale_garden");
    Biome CUSTOM = org.bukkit.craftbukkit.block.CraftBiome.create("custom");

    /** 이름(상수 이름)으로 찾는다. 없으면 IllegalArgumentException, null 은 NullPointerException(열거형과 같다). */
    static Biome valueOf(String name) { return org.bukkit.craftbukkit.block.CraftBiome.valueOf(name); }

    /** 선언 순서의 새 배열. */
    static Biome[] values() { return org.bukkit.craftbukkit.block.CraftBiome.values(); }

    /** 번역 키(biome.minecraft.plains). */
    @Override
    default String translationKey() { return "biome.minecraft." + getKey().getKey(); }

    /** 호환 모듈 전용 — 바닐라 키로 찾기(없으면 null, CUSTOM 은 키로 찾지 않는다). */
    static Biome byKey(org.bukkit.NamespacedKey key) {
        if (key == null) return null;
        values();   // 상수를 먼저 만든다
        return org.bukkit.craftbukkit.block.CraftBiome.byKey(key);
    }
}
