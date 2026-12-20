package org.domi.furnace.compat.nms;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.random.SimpleWeightedRandomList;
import net.minecraft.util.valueproviders.BiasedToBottomInt;
import net.minecraft.util.valueproviders.ClampedInt;
import net.minecraft.util.valueproviders.ClampedNormalFloat;
import net.minecraft.util.valueproviders.ClampedNormalInt;
import net.minecraft.util.valueproviders.ConstantFloat;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.FloatProvider;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.TrapezoidFloat;
import net.minecraft.util.valueproviders.UniformFloat;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.util.valueproviders.WeightedListInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.carver.CanyonCarverConfiguration;
import net.minecraft.world.level.levelgen.carver.CarverDebugSettings;
import net.minecraft.world.level.levelgen.carver.CaveCarverConfiguration;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;
import net.minecraft.world.level.levelgen.feature.WeightedPlacedFeature;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.RandomBooleanFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.RandomFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.RandomPatchConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleRandomFeatureConfiguration;
import net.minecraft.world.level.levelgen.carver.WorldCarver;
import net.minecraft.world.level.levelgen.heightproviders.BiasedToBottomHeight;
import net.minecraft.world.level.levelgen.heightproviders.ConstantHeight;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.heightproviders.TrapezoidHeight;
import net.minecraft.world.level.levelgen.heightproviders.UniformHeight;
import net.minecraft.world.level.levelgen.heightproviders.VeryBiasedToBottomHeight;
import net.minecraft.world.level.levelgen.heightproviders.WeightedListHeight;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.BlockPredicateFilter;
import net.minecraft.world.level.levelgen.placement.CarvingMaskPlacement;
import net.minecraft.world.level.levelgen.placement.CountOnEveryLayerPlacement;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.EnvironmentScanPlacement;
import net.minecraft.world.level.levelgen.placement.FixedPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.HeightmapPlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.NoiseBasedCountPlacement;
import net.minecraft.world.level.levelgen.placement.NoiseThresholdCountPlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RandomOffsetPlacement;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraft.world.level.levelgen.placement.SurfaceRelativeThresholdFilter;
import net.minecraft.world.level.levelgen.placement.SurfaceWaterDepthFilter;
import net.minecraft.world.level.material.Fluid;

/**
 * 서버 내장 월드젠 JSON → Paper 객체(바이옴 장식 다리, 2026-12-20). 배치 조건·정수/실수/높이 공급자·수직 기준·블록 조건·설정된 카버를 Paper 공장 메서드로 만든다 —
 * 바닐라 코덱이 읽은 것과 같은 객체(같은 종류·값·기본값)다. DataFixerUpper 없이도 돌도록 코덱을 쓰지 않는다(DFU 는 그것을 쓰는 플러그인이 있을 때만 붙는다).
 * 만든 객체는 전체 껍데기(Paper 몸통) 클래스이므로 껍데기가 없는 세계에서는 {@link LinkageError} — 부르는 쪽({@link NmsWorldgen})이 처음 읽을 때 만들고 실패를 알린다.
 * 모르는 종류는 {@link IllegalArgumentException}(바닐라 코덱도 그 항목을 읽지 못한다).
 */
final class NmsWorldgenJson {

    private NmsWorldgenJson() {}

    // ------------------------------------------------------------------ 배치 조건

    static List<PlacementModifier> placement(JsonArray array) {
        List<PlacementModifier> out = new ArrayList<>(array.size());
        for (JsonElement e : array) out.add(modifier(e.getAsJsonObject()));
        return List.copyOf(out);
    }

    static PlacementModifier modifier(JsonObject o) {
        return switch (type(o)) {
            case "minecraft:count" -> CountPlacement.of(intProvider(o.get("count")));
            case "minecraft:rarity_filter" -> RarityFilter.onAverageOnceEvery(o.get("chance").getAsInt());
            case "minecraft:heightmap" -> HeightmapPlacement.onHeightmap(heightmap(o.get("heightmap")));
            case "minecraft:in_square" -> InSquarePlacement.spread();
            case "minecraft:biome" -> BiomeFilter.biome();
            case "minecraft:block_predicate_filter" -> BlockPredicateFilter.forPredicate(predicate(o.get("predicate")));
            case "minecraft:surface_water_depth_filter" -> SurfaceWaterDepthFilter.forMaxDepth(o.get("max_water_depth").getAsInt());
            case "minecraft:noise_threshold_count" -> NoiseThresholdCountPlacement.of(o.get("noise_level").getAsDouble(),
                    o.get("below_noise").getAsInt(), o.get("above_noise").getAsInt());
            case "minecraft:noise_based_count" -> NoiseBasedCountPlacement.of(o.get("noise_to_count_ratio").getAsInt(),
                    o.get("noise_factor").getAsDouble(), o.has("noise_offset") ? o.get("noise_offset").getAsDouble() : 0.0);
            case "minecraft:count_on_every_layer" -> CountOnEveryLayerPlacement.of(intProvider(o.get("count")));
            case "minecraft:environment_scan" -> EnvironmentScanPlacement.scanningFor(direction(o.get("direction_of_search")),
                    predicate(o.get("target_condition")),
                    o.has("allowed_search_condition") ? predicate(o.get("allowed_search_condition")) : BlockPredicate.alwaysTrue(),
                    o.get("max_steps").getAsInt());
            case "minecraft:height_range" -> HeightRangePlacement.of(height(o.get("height")));
            case "minecraft:random_offset" -> RandomOffsetPlacement.of(intProvider(o.get("xz_spread")), intProvider(o.get("y_spread")));
            case "minecraft:surface_relative_threshold_filter" -> SurfaceRelativeThresholdFilter.of(heightmap(o.get("heightmap")),
                    o.has("min_inclusive") ? o.get("min_inclusive").getAsInt() : Integer.MIN_VALUE,
                    o.has("max_inclusive") ? o.get("max_inclusive").getAsInt() : Integer.MAX_VALUE);
            case "minecraft:carving_mask" -> CarvingMaskPlacement.forStep(carving(o.get("step").getAsString()));
            case "minecraft:fixed_placement" -> {
                JsonArray ps = o.getAsJsonArray("positions");
                BlockPos[] positions = new BlockPos[ps.size()];
                for (int i = 0; i < positions.length; i++) { Vec3i v = vec(ps.get(i)); positions[i] = new BlockPos(v.getX(), v.getY(), v.getZ()); }
                yield FixedPlacement.of(positions);
            }
            default -> throw new IllegalArgumentException("unknown placement modifier type " + type(o));
        };
    }

    // ------------------------------------------------------------------ 값 공급자

    static IntProvider intProvider(JsonElement e) {
        if (e.isJsonPrimitive()) return ConstantInt.of(e.getAsInt());
        JsonObject o = e.getAsJsonObject();
        return switch (type(o)) {
            case "minecraft:constant" -> ConstantInt.of(o.get("value").getAsInt());
            case "minecraft:uniform" -> UniformInt.of(o.get("min_inclusive").getAsInt(), o.get("max_inclusive").getAsInt());
            case "minecraft:biased_to_bottom" -> BiasedToBottomInt.of(o.get("min_inclusive").getAsInt(), o.get("max_inclusive").getAsInt());
            case "minecraft:clamped" -> ClampedInt.of(intProvider(o.get("source")), o.get("min_inclusive").getAsInt(), o.get("max_inclusive").getAsInt());
            case "minecraft:clamped_normal" -> ClampedNormalInt.of(o.get("mean").getAsFloat(), o.get("deviation").getAsFloat(),
                    o.get("min_inclusive").getAsInt(), o.get("max_inclusive").getAsInt());
            case "minecraft:weighted_list" -> {
                SimpleWeightedRandomList.Builder<IntProvider> b = SimpleWeightedRandomList.builder();
                for (JsonElement w : o.getAsJsonArray("distribution")) {
                    JsonObject entry = w.getAsJsonObject();
                    b = b.add(intProvider(entry.get("data")), entry.get("weight").getAsInt());
                }
                yield new WeightedListInt(b.build());
            }
            default -> throw new IllegalArgumentException("unknown int provider type " + type(o));
        };
    }

    static FloatProvider floatProvider(JsonElement e) {
        if (e.isJsonPrimitive()) return ConstantFloat.of(e.getAsFloat());
        JsonObject o = e.getAsJsonObject();
        return switch (type(o)) {
            case "minecraft:constant" -> ConstantFloat.of(o.get("value").getAsFloat());
            case "minecraft:uniform" -> UniformFloat.of(o.get("min_inclusive").getAsFloat(), o.get("max_exclusive").getAsFloat());
            case "minecraft:clamped_normal" -> ClampedNormalFloat.of(o.get("mean").getAsFloat(), o.get("deviation").getAsFloat(),
                    o.get("min").getAsFloat(), o.get("max").getAsFloat());
            case "minecraft:trapezoid" -> TrapezoidFloat.of(o.get("min").getAsFloat(), o.get("max").getAsFloat(), o.get("plateau").getAsFloat());
            default -> throw new IllegalArgumentException("unknown float provider type " + type(o));
        };
    }

    /** 바닐라 HeightProvider.CODEC: 수직 기준 하나면 ConstantHeight, 아니면 종류별. */
    static HeightProvider height(JsonElement e) {
        JsonObject o = e.getAsJsonObject();
        if (!o.has("type")) return ConstantHeight.of(anchor(o));
        return switch (type(o)) {
            case "minecraft:constant" -> ConstantHeight.of(anchor(o.get("value")));
            case "minecraft:uniform" -> UniformHeight.of(anchor(o.get("min_inclusive")), anchor(o.get("max_inclusive")));
            case "minecraft:biased_to_bottom" -> BiasedToBottomHeight.of(anchor(o.get("min_inclusive")), anchor(o.get("max_inclusive")),
                    o.has("inner") ? o.get("inner").getAsInt() : 1);
            case "minecraft:very_biased_to_bottom" -> VeryBiasedToBottomHeight.of(anchor(o.get("min_inclusive")), anchor(o.get("max_inclusive")),
                    o.has("inner") ? o.get("inner").getAsInt() : 1);
            case "minecraft:trapezoid" -> TrapezoidHeight.of(anchor(o.get("min_inclusive")), anchor(o.get("max_inclusive")),
                    o.has("plateau") ? o.get("plateau").getAsInt() : 0);
            case "minecraft:weighted_list" -> {
                SimpleWeightedRandomList.Builder<HeightProvider> b = SimpleWeightedRandomList.builder();
                for (JsonElement w : o.getAsJsonArray("distribution")) {
                    JsonObject entry = w.getAsJsonObject();
                    b = b.add(height(entry.get("data")), entry.get("weight").getAsInt());
                }
                yield new WeightedListHeight(b.build());
            }
            default -> throw new IllegalArgumentException("unknown height provider type " + type(o));
        };
    }

    static VerticalAnchor anchor(JsonElement e) {
        JsonObject o = e.getAsJsonObject();
        if (o.has("absolute")) return VerticalAnchor.absolute(o.get("absolute").getAsInt());
        if (o.has("above_bottom")) return VerticalAnchor.aboveBottom(o.get("above_bottom").getAsInt());
        if (o.has("below_top")) return VerticalAnchor.belowTop(o.get("below_top").getAsInt());
        throw new IllegalArgumentException("not a vertical anchor: " + o);
    }

    // ------------------------------------------------------------------ 블록 조건

    static BlockPredicate predicate(JsonElement e) {
        JsonObject o = e.getAsJsonObject();
        return switch (type(o)) {
            case "minecraft:matching_blocks" -> BlockPredicate.matchesBlocks(offset(o), entries(o.get("blocks"), BuiltInRegistries.BLOCK, "blocks"));
            case "minecraft:matching_block_tag" -> BlockPredicate.matchesTag(offset(o),
                    TagKey.create(Registries.BLOCK, ResourceLocation.parse(o.get("tag").getAsString())));
            case "minecraft:matching_fluids" -> BlockPredicate.matchesFluids(offset(o), entries(o.get("fluids"), BuiltInRegistries.FLUID, "fluids"));
            case "minecraft:solid" -> BlockPredicate.solid(offset(o));
            case "minecraft:replaceable" -> BlockPredicate.replaceable(offset(o));
            case "minecraft:would_survive" -> BlockPredicate.wouldSurvive(state(o.get("state")), offset(o));
            case "minecraft:has_sturdy_face" -> BlockPredicate.hasSturdyFace(offset(o), direction(o.get("direction")));
            case "minecraft:inside_world_bounds" -> BlockPredicate.insideWorld(offset(o));
            case "minecraft:all_of" -> BlockPredicate.allOf(predicates(o));
            case "minecraft:any_of" -> BlockPredicate.anyOf(predicates(o));
            case "minecraft:not" -> BlockPredicate.not(predicate(o.get("predicate")));
            case "minecraft:true" -> BlockPredicate.alwaysTrue();
            case "minecraft:unobstructed" -> BlockPredicate.unobstructed(offset(o));
            default -> throw new IllegalArgumentException("unknown block predicate type " + type(o));
        };
    }

    private static List<BlockPredicate> predicates(JsonObject o) {
        List<BlockPredicate> out = new ArrayList<>();
        for (JsonElement p : o.getAsJsonArray("predicates")) out.add(predicate(p));
        return out;
    }

    /** 바닐라 offset 칸(없으면 0,0,0). */
    private static Vec3i offset(JsonObject o) { return o.has("offset") ? vec(o.get("offset")) : Vec3i.ZERO; }

    private static Vec3i vec(JsonElement e) {
        JsonArray a = e.getAsJsonArray();
        return new Vec3i(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt());
    }

    /** 바로 적은 항목 묶음(이름 하나 또는 목록). 태그 꼴("#…")은 이 공장들이 받지 않는다(바닐라 데이터에는 없다). */
    private static <T> List<T> entries(JsonElement e, net.minecraft.core.Registry<T> registry, String field) {
        List<String> names = new ArrayList<>();
        if (e.isJsonArray()) for (JsonElement n : e.getAsJsonArray()) names.add(n.getAsString());
        else names.add(e.getAsString());
        List<T> out = new ArrayList<>(names.size());
        for (String n : names) {
            if (n.startsWith("#")) throw new IllegalArgumentException("tag form of " + field + " is not supported: " + n);
            T value = registry.getOptional(ResourceLocation.parse(n)).orElseThrow(() -> new IllegalArgumentException("unknown " + field + " entry " + n));
            out.add(value);
        }
        return out;
    }

    /** 바닐라 RegistryCodecs.homogeneousList: 태그("#…")면 이름 있는 묶음, 아니면 바로 적은 묶음. */
    static HolderSet<Block> blockSet(JsonElement e) {
        if (e.isJsonPrimitive() && e.getAsString().startsWith("#")) {
            return BuiltInRegistries.BLOCK.getOrCreateTag(TagKey.create(Registries.BLOCK, ResourceLocation.parse(e.getAsString().substring(1))));
        }
        return HolderSet.direct(Block::builtInRegistryHolder, entries(e, BuiltInRegistries.BLOCK, "blocks"));
    }

    /** 바닐라 BlockState.CODEC: 이름의 기본 상태에 적힌 속성만 바꾼다(없는·읽을 수 없는 값은 기본값). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static BlockState state(JsonElement e) {
        JsonObject o = e.getAsJsonObject();
        String name = o.get("Name").getAsString();
        Block block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(name))
                .orElseThrow(() -> new IllegalArgumentException("unknown block " + name));
        BlockState s = block.defaultBlockState();
        JsonObject props = o.has("Properties") && o.get("Properties").isJsonObject() ? o.getAsJsonObject("Properties") : null;
        if (props == null) return s;
        for (Map.Entry<String, JsonElement> p : props.entrySet()) {
            Property property = block.getStateDefinition().getProperty(p.getKey());
            if (property == null || !p.getValue().isJsonPrimitive()) continue;
            var value = property.getValue(p.getValue().getAsString());
            if (value.isPresent()) s = (BlockState) s.setValue(property, (Comparable) value.get());
        }
        return s;
    }

    // ------------------------------------------------------------------ 설정된 카버

    static ConfiguredWorldCarver<?> carver(JsonObject o) {
        JsonObject c = o.getAsJsonObject("config");
        float probability = c.get("probability").getAsFloat();
        HeightProvider y = height(c.get("y"));
        FloatProvider yScale = floatProvider(c.get("yScale"));
        VerticalAnchor lavaLevel = anchor(c.get("lava_level"));
        CarverDebugSettings debug = debug(c.get("debug_settings"));
        HolderSet<Block> replaceable = blockSet(c.get("replaceable"));
        return switch (type(o)) {
            case "minecraft:cave", "minecraft:nether_cave" -> {
                var config = new CaveCarverConfiguration(probability, y, yScale, lavaLevel, debug, replaceable,
                        floatProvider(c.get("horizontal_radius_multiplier")), floatProvider(c.get("vertical_radius_multiplier")),
                        floatProvider(c.get("floor_level")));
                yield new ConfiguredWorldCarver<>(type(o).equals("minecraft:cave") ? WorldCarver.CAVE : WorldCarver.NETHER_CAVE, config);
            }
            case "minecraft:canyon" -> {
                JsonObject s = c.getAsJsonObject("shape");
                var shape = new CanyonCarverConfiguration.CanyonShapeConfiguration(floatProvider(s.get("distance_factor")),
                        floatProvider(s.get("thickness")), s.get("width_smoothness").getAsInt(), floatProvider(s.get("horizontal_radius_factor")),
                        s.get("vertical_radius_default_factor").getAsFloat(), s.get("vertical_radius_center_factor").getAsFloat());
                yield new ConfiguredWorldCarver<>(WorldCarver.CANYON, new CanyonCarverConfiguration(probability, y, yScale, lavaLevel, debug,
                        replaceable, floatProvider(c.get("vertical_rotation")), shape));
            }
            default -> throw new IllegalArgumentException("unknown carver type " + type(o));
        };
    }

    /** 바닐라 CarverDebugSettings.CODEC: 칸이 없으면 DEFAULT, 있으면 빠진 값만 기본값(디버그 꺼짐, 아카시아 단추·양초·주황 색유리·유리). */
    private static CarverDebugSettings debug(JsonElement e) {
        CarverDebugSettings d = CarverDebugSettings.DEFAULT;
        if (e == null) return d;
        JsonObject o = e.getAsJsonObject();
        return CarverDebugSettings.of(o.has("debug_mode") && o.get("debug_mode").getAsBoolean(),
                o.has("air_state") ? state(o.get("air_state")) : d.getAirState(),
                o.has("water_state") ? state(o.get("water_state")) : d.getWaterState(),
                o.has("lava_state") ? state(o.get("lava_state")) : d.getLavaState(),
                o.has("barrier_state") ? state(o.get("barrier_state")) : d.getBarrierState());
    }

    static GenerationStep.Carving carving(String name) {
        return switch (name) {
            case "air" -> GenerationStep.Carving.AIR;
            case "liquid" -> GenerationStep.Carving.LIQUID;
            default -> throw new IllegalArgumentException("unknown carving step " + name);
        };
    }

    // ------------------------------------------------------------------ 지형지물 설정(2단계, 2026-12-20)

    /** 설정을 옮기는 종류: 무작위 조각(꽃 셋)과 하위 지형지물을 내놓는 선택기 셋(바닐라 getFeatures 를 덮는 설정은 이 셋뿐 — 1.21.1 javap). */
    static final java.util.Set<String> CONFIG_TYPES = java.util.Set.of(
            "minecraft:flower", "minecraft:no_bonemeal_flower", "minecraft:random_patch",
            "minecraft:random_selector", "minecraft:simple_random_selector", "minecraft:random_boolean_selector");

    /** 바닐라에서 하위 지형지물을 내놓는 설정의 종류. */
    static final java.util.Set<String> SELECTOR_TYPES = java.util.Set.of(
            "minecraft:random_selector", "minecraft:simple_random_selector", "minecraft:random_boolean_selector");

    /**
     * 설정된 지형지물 JSON 의 {@code config} 를 Paper 설정으로(바닐라 코덱의 이름·기본값 그대로). {@code placed} 는 하위 배치된 지형지물
     * (이름 또는 바로 적은 것)을 손잡이로 바꾼다. {@link #CONFIG_TYPES} 밖의 종류는 IllegalArgumentException.
     */
    static FeatureConfiguration featureConfig(String type, JsonObject c,
            java.util.function.Function<JsonElement, net.minecraft.core.Holder<PlacedFeature>> placed,
            java.util.function.Function<JsonElement, HolderSet<PlacedFeature>> placedSet) {
        return switch (type) {
            // RandomPatchConfiguration.CODEC: tries(양수, 128) · xz_spread(0 이상, 7) · y_spread(0 이상, 3) · feature
            case "minecraft:flower", "minecraft:no_bonemeal_flower", "minecraft:random_patch" -> new RandomPatchConfiguration(
                    c.has("tries") ? c.get("tries").getAsInt() : 128,
                    c.has("xz_spread") ? c.get("xz_spread").getAsInt() : 7,
                    c.has("y_spread") ? c.get("y_spread").getAsInt() : 3,
                    placed.apply(c.get("feature")));
            case "minecraft:random_selector" -> {
                List<WeightedPlacedFeature> features = new ArrayList<>();
                for (JsonElement w : c.getAsJsonArray("features")) {
                    JsonObject o = w.getAsJsonObject();
                    features.add(new WeightedPlacedFeature(placed.apply(o.get("feature")), o.get("chance").getAsFloat()));
                }
                yield new RandomFeatureConfiguration(List.copyOf(features), placed.apply(c.get("default")));
            }
            case "minecraft:simple_random_selector" -> new SimpleRandomFeatureConfiguration(placedSet.apply(c.get("features")));
            case "minecraft:random_boolean_selector" -> new RandomBooleanFeatureConfiguration(
                    placed.apply(c.get("feature_true")), placed.apply(c.get("feature_false")));
            default -> throw new IllegalArgumentException("the configuration of " + type + " is not translated");
        };
    }

    // ------------------------------------------------------------------ 공통

    private static String type(JsonObject o) {
        String t = o.get("type").getAsString();
        return t.indexOf(':') < 0 ? "minecraft:" + t : t;
    }

    private static Heightmap.Types heightmap(JsonElement e) { return Heightmap.Types.valueOf(e.getAsString()); }

    private static Direction direction(JsonElement e) {
        Direction d = Direction.byName(e.getAsString());
        if (d == null) throw new IllegalArgumentException("unknown direction " + e);
        return d;
    }
}
