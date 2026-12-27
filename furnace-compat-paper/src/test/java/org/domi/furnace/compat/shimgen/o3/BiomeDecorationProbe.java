package org.domi.furnace.compat.shimgen.o3;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsWorldgen;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 바이옴 장식 다리(2026-12-20) — shim 쪽. {@link BiomeDecorationShellTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다.
 * 정답기는 Paper 코덱이다: 서버 내장 JSON 을 Paper 코덱으로 푼 객체와 손 번역기({@code NmsWorldgenJson})가 만든 객체를 같은 Paper 코덱으로 다시 써서 견준다
 * — 종류·값·기본값이 하나라도 다르면 쓴 JSON 이 다르다. 그리고 바이옴 생성 설정의 칸(장식 단계·카버)이 내장 바이옴 JSON 의 이름과 같은지,
 * 2단계: 설정된 지형지물의 getFeatures·무작위 조각 설정·꽃 목록이 JSON 과 같은지, Paper 뼛가루 몸통이 꽃을 피우는지 본다.
 */
public final class BiomeDecorationProbe {

    private BiomeDecorationProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    @SuppressWarnings("unchecked")
    static <T> T staticField(String owner, String field) throws ReflectiveOperationException {
        return (T) Class.forName(owner, true, BiomeDecorationProbe.class.getClassLoader()).getField(field).get(null);
    }

    static JsonObject json(FurnaceTestServer server, String registry, String id) {
        return JsonParser.parseString(server.api().gameRegistries().worldgenJson(registry, id).orElseThrow()).getAsJsonObject();
    }

    static final String CONFIGURED = "minecraft:worldgen/configured_feature";

    static Object call(Object target, String method) throws ReflectiveOperationException {
        return target.getClass().getMethod(method).invoke(target);
    }

    /** 설정된 지형지물의 이름 꼴: 종류, 레지스트리 항목이면 "종류@id". */
    static String name(net.minecraft.core.Registry<ConfiguredFeature<?, ?>> registry, ConfiguredFeature<?, ?> f) {
        ResourceLocation key = registry.getKey(f);
        return f.feature().furnaceTypeId() + (key == null ? "" : "@" + key);
    }

    /** 바닐라 ConfiguredFeature#getFeatures 를 JSON 으로: 자기, 그다음 선택기 셋만 하위 배치된 지형지물의 것(1.21.1 javap). */
    static void expectedFeatures(FurnaceTestServer server, JsonObject configured, String id, List<String> out) {
        String type = configured.get("type").getAsString();
        out.add(type + (id == null ? "" : "@" + id));
        JsonObject c = configured.getAsJsonObject("config");
        switch (type) {
            case "minecraft:random_selector" -> {
                for (JsonElement w : c.getAsJsonArray("features")) expectedPlaced(server, w.getAsJsonObject().get("feature"), out);
                expectedPlaced(server, c.get("default"), out);
            }
            case "minecraft:simple_random_selector" -> {
                JsonElement fs = c.get("features");
                if (fs.isJsonPrimitive() && fs.getAsString().startsWith("#")) throw new IllegalStateException("tag in " + id);
                if (fs.isJsonArray()) {
                    for (JsonElement f : fs.getAsJsonArray()) expectedPlaced(server, f, out);
                } else {
                    expectedPlaced(server, fs, out);
                }
            }
            case "minecraft:random_boolean_selector" -> {
                expectedPlaced(server, c.get("feature_true"), out);
                expectedPlaced(server, c.get("feature_false"), out);
            }
            default -> { }
        }
    }

    static void expectedPlaced(FurnaceTestServer server, JsonElement placed, List<String> out) {
        JsonObject p = placed.isJsonPrimitive() ? json(server, "minecraft:worldgen/placed_feature", placed.getAsString()) : placed.getAsJsonObject();
        JsonElement f = p.get("feature");
        if (f.isJsonPrimitive()) {
            expectedFeatures(server, json(server, CONFIGURED, f.getAsString()), f.getAsString(), out);
        } else {
            expectedFeatures(server, f.getAsJsonObject(), null, out);
        }
    }

    /** 풀 7x7 판(위는 공기)에 Paper 뼛가루 몸통을 씨앗 여럿으로 — 꽃 갈래(nextInt(8)==0)를 지나면 꽃이 생긴다. */
    static void bonemeal(FurnaceTestServer server, MethodHandles.Lookup lookup, List<String> out) throws Throwable {
        var at = new org.domi.furnace.api.world.BlockPos(6 * 16 + 8, -40, 6 * 16 + 8);
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) server.loadChunk(at.chunkX() + dx, at.chunkZ() + dz);
        net.minecraft.server.level.ServerLevel level = ((org.bukkit.craftbukkit.CraftWorld) org.domi.furnace.compat.paper.Compat.world(server.overworld())).getHandle();
        net.minecraft.core.BlockPos center = new net.minecraft.core.BlockPos(at.x(), at.y(), at.z());
        var perform = lookup.findVirtual(net.minecraft.world.level.block.GrassBlock.class, "performBonemeal", MethodType.methodType(void.class,
                net.minecraft.server.level.ServerLevel.class, net.minecraft.util.RandomSource.class, net.minecraft.core.BlockPos.class,
                net.minecraft.world.level.block.state.BlockState.class));
        int flowers = server.onRegion(at, () -> {
            var grass = net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState();
            int found = 0;
            for (long seed = 1; seed <= 12 && found == 0; seed++) {
                for (int y = 0; y <= 3; y++)
                    for (int x = -7; x <= 7; x++)
                        for (int z = -7; z <= 7; z++)
                            level.setBlock(center.offset(x, y, z), y == 0 ? grass : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                try {
                    perform.invoke(net.minecraft.world.level.block.Blocks.GRASS_BLOCK, level, net.minecraft.util.RandomSource.create(seed), center, grass);
                } catch (Throwable t) {
                    out.add("performBonemeal seed " + seed + ": " + t + " at " + java.util.Arrays.toString(java.util.Arrays.copyOf(t.getStackTrace(), Math.min(14, t.getStackTrace().length))));
                    return 0;
                }
                for (int x = -7; x <= 7; x++)
                    for (int z = -7; z <= 7; z++) {
                        var b = level.getBlockState(center.offset(x, 1, z));
                        if (b.is(net.minecraft.tags.BlockTags.SMALL_FLOWERS)) found++;
                    }
            }
            return found;
        });
        check(out, "bonemeal grew a flower", true, flowers > 0);
    }

    public static List<String> run() throws Throwable {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            DynamicOps<JsonElement> json = staticField("com.mojang.serialization.JsonOps", "INSTANCE");
            RegistryOps<JsonElement> ops = RegistryOps.create(json, RegistryAccess.SERVER);

            // 1. 배치된 지형지물 전부: 번역한 배치 조건 = Paper 코덱이 푼 배치 조건(다시 쓴 JSON 으로)
            Codec<PlacementModifier> modifier = staticField("net.minecraft.world.level.levelgen.placement.PlacementModifier", "CODEC");
            var placed = NmsWorldgen.placedFeatures();
            int modifiers = 0;
            for (ResourceLocation id : placed.keySet()) {
                JsonArray src = json(server, "minecraft:worldgen/placed_feature", id.toString()).getAsJsonArray("placement");
                List<PlacementModifier> mine = placed.get(id).placement();
                check(out, id + " placement size", src.size(), mine.size());
                for (int i = 0; i < Math.min(src.size(), mine.size()); i++) {
                    PlacementModifier paper = modifier.parse(ops, src.get(i)).getOrThrow(false, bad -> { });
                    check(out, id + " placement " + i, modifier.encodeStart(ops, paper).getOrThrow(false, bad -> { }), modifier.encodeStart(ops, mine.get(i)).getOrThrow(false, bad -> { }));
                    modifiers++;
                }
            }
            check(out, "placed features read", true, placed.keySet().size() > 200 && modifiers > 700);

            // 2. 설정된 카버 전부: 같은 방법(ConfiguredWorldCarver.DIRECT_CODEC)
            Codec<ConfiguredWorldCarver<?>> carver = staticField("net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver", "DIRECT_CODEC");
            var carvers = NmsWorldgen.configuredCarvers();
            check(out, "carver ids", List.of("minecraft:canyon", "minecraft:cave", "minecraft:cave_extra_underground", "minecraft:nether_cave"),
                    carvers.keySet().stream().map(ResourceLocation::toString).sorted().toList());
            for (ResourceLocation id : carvers.keySet()) {
                JsonObject src = json(server, "minecraft:worldgen/configured_carver", id.toString());
                ConfiguredWorldCarver<?> paper = carver.parse(ops, src).getOrThrow(false, bad -> { });
                check(out, id + " carver", carver.encodeStart(ops, paper).getOrThrow(false, bad -> { }), carver.encodeStart(ops, carvers.get(id)).getOrThrow(false, bad -> { }));
            }

            // 3. 들판 바이옴의 생성 설정: 장식 단계마다 내장 JSON 의 이름 순서 그대로, 카버는 공기 단계에 셋
            Biome plains = RegistryAccess.SERVER.registryOrThrow(Registries.BIOME).get(new ResourceLocation("minecraft:plains"));
            BiomeGenerationSettings settings = plains.getGenerationSettings();
            check(out, "same settings object", true, settings == plains.getGenerationSettings());
            var lookup = MethodHandles.publicLookup();
            @SuppressWarnings("unchecked")
            List<HolderSet<PlacedFeature>> features = (List<HolderSet<PlacedFeature>>) lookup.findVirtual(BiomeGenerationSettings.class, "features",
                    MethodType.methodType(List.class)).invoke(settings);
            JsonArray steps = json(server, "minecraft:worldgen/biome", "minecraft:plains").getAsJsonArray("features");
            check(out, "plains steps", steps.size(), features.size());
            for (int s = 0; s < Math.min(steps.size(), features.size()); s++) {
                List<String> want = new ArrayList<>();
                for (JsonElement e : steps.get(s).getAsJsonArray()) want.add(e.getAsString());
                List<String> got = features.get(s).stream().map(h -> h.unwrapKey().map(k -> k.location().toString()).orElse("?")).toList();
                check(out, "plains step " + s, want, got);
            }
            PlacedFeature lavaLake = placed.get(new ResourceLocation("minecraft:lake_lava_underground"));
            PlacedFeature endSpike = placed.get(new ResourceLocation("minecraft:end_spike"));
            var hasFeature = lookup.findVirtual(BiomeGenerationSettings.class, "hasFeature", MethodType.methodType(boolean.class, PlacedFeature.class));
            check(out, "plains has lava lake", true, (boolean) hasFeature.invoke(settings, lavaLake));
            check(out, "plains has no end spike", false, (boolean) hasFeature.invoke(settings, endSpike));
            @SuppressWarnings("unchecked")
            Iterable<Holder<ConfiguredWorldCarver<?>>> air = (Iterable<Holder<ConfiguredWorldCarver<?>>>) lookup.findVirtual(BiomeGenerationSettings.class,
                    "getCarvers", MethodType.methodType(Iterable.class, GenerationStep.Carving.class)).invoke(settings, GenerationStep.Carving.AIR);
            List<String> airIds = new ArrayList<>();
            for (Holder<ConfiguredWorldCarver<?>> h : air) {
                airIds.add(h.unwrapKey().map(k -> k.location().toString()).orElse("?"));
                check(out, "air carver value is the registry's", carvers.get(h.unwrapKey().orElseThrow().location()), h.value());
            }
            check(out, "plains air carvers", List.of("minecraft:cave", "minecraft:cave_extra_underground", "minecraft:canyon"), airIds);
            @SuppressWarnings("unchecked")
            Iterable<?> liquid = (Iterable<?>) lookup.findVirtual(BiomeGenerationSettings.class, "getCarvers",
                    MethodType.methodType(Iterable.class, GenerationStep.Carving.class)).invoke(settings, GenerationStep.Carving.LIQUID);
            check(out, "plains liquid carvers empty", false, liquid.iterator().hasNext());

            // 4. 지형지물 설정(2단계): 설정된 지형지물 전부의 getFeatures 가 바닐라 규칙(선택기 셋만 하위를 내놓는다)으로 JSON 에서 센 차례와 같고,
            //    무작위 조각(꽃 셋)의 설정 값·하위 배치된 지형지물이 JSON 과 같다
            var configured = NmsWorldgen.configuredFeatures();
            int patches = 0;
            int selectors = 0;
            for (ResourceLocation id : configured.keySet()) {
                JsonObject src = json(server, CONFIGURED, id.toString());
                ConfiguredFeature<?, ?> mine = configured.get(id);
                List<String> want = new ArrayList<>();
                expectedFeatures(server, src, id.toString(), want);
                check(out, id + " getFeatures", want, mine.getFeatures().map(f -> name(configured, f)).toList());
                String type = src.get("type").getAsString();
                if (type.endsWith("random_selector") || type.endsWith("random_boolean_selector")) selectors++;
                if (type.equals("minecraft:flower") || type.equals("minecraft:no_bonemeal_flower") || type.equals("minecraft:random_patch")) {
                    patches++;
                    JsonObject c = src.getAsJsonObject("config");
                    Object cfg = mine.config();
                    check(out, id + " config class", "RandomPatchConfiguration", cfg.getClass().getSimpleName());
                    check(out, id + " tries", c.has("tries") ? c.get("tries").getAsInt() : 128, call(cfg, "tries"));
                    check(out, id + " xz_spread", c.has("xz_spread") ? c.get("xz_spread").getAsInt() : 7, call(cfg, "xzSpread"));
                    check(out, id + " y_spread", c.has("y_spread") ? c.get("y_spread").getAsInt() : 3, call(cfg, "ySpread"));
                    @SuppressWarnings("unchecked")
                    Holder<PlacedFeature> sub = (Holder<PlacedFeature>) call(cfg, "feature");
                    JsonElement f = c.get("feature");
                    if (f.isJsonPrimitive()) {
                        check(out, id + " patch feature", f.getAsString(), sub.unwrapKey().map(k -> k.location().toString()).orElse("?"));
                    } else {
                        JsonArray srcPlacement = f.getAsJsonObject().getAsJsonArray("placement");
                        List<PlacementModifier> got = sub.value().placement();
                        check(out, id + " patch placement size", srcPlacement.size(), got.size());
                        for (int k = 0; k < Math.min(srcPlacement.size(), got.size()); k++) {
                            PlacementModifier paper = modifier.parse(ops, srcPlacement.get(k)).getOrThrow(false, bad -> { });
                            check(out, id + " patch placement " + k, modifier.encodeStart(ops, paper).getOrThrow(false, bad -> { }), modifier.encodeStart(ops, got.get(k)).getOrThrow(false, bad -> { }));
                        }
                    }
                }
            }
            check(out, "patches and selectors read", true, patches > 20 && selectors > 10);

            // 5. 꽃 목록(바닐라 getFlowerFeatures): 바이옴의 배치된 지형지물 전부에서 꽃 종류만, 차례대로 — 들판은 flower_plain 하나
            @SuppressWarnings("unchecked")
            List<ConfiguredFeature<?, ?>> flowers = (List<ConfiguredFeature<?, ?>>) lookup.findVirtual(BiomeGenerationSettings.class, "getFlowerFeatures",
                    MethodType.methodType(List.class)).invoke(settings);
            List<String> wantFlowers = new ArrayList<>();
            for (JsonElement step : steps) {
                for (JsonElement e : step.getAsJsonArray()) {
                    List<String> all = new ArrayList<>();
                    expectedPlaced(server, e, all);
                    for (String n : all) if (n.startsWith("minecraft:flower@") || n.equals("minecraft:flower")) wantFlowers.add(n);
                }
            }
            check(out, "plains flowers", wantFlowers, flowers.stream().map(f -> name(configured, f)).toList());
            check(out, "plains flower is flower_plain", List.of("minecraft:flower@minecraft:flower_plain"), wantFlowers);

            // 6. Paper GrassBlock#performBonemeal(꽃 갈래 1/8 — 꽃 목록 첫째의 무작위 조각 하위를 서버가 놓는다): 풀 위에 꽃이 핀다
            bonemeal(server, lookup, out);

            // 8. 3단계: 지형지물 종류는 Paper 레지스트리의 같은 객체(Feature.ORE 등), 나머지 설정은 Paper 설정 코덱으로 — 다시 쓴 JSON 이
            //    서버 JSON 을 Paper 코덱으로 푼 것과 같다(화석은 처리 목록 레지스트리로). 이름 없는 지형지물은 Paper 코덱으로 쓴 글을 서버에 넘긴다
            net.minecraft.core.Registry<Object> featureRegistry = staticField("net.minecraft.core.registries.BuiltInRegistries", "FEATURE");
            Codec<Object> direct = staticField("net.minecraft.world.level.levelgen.feature.ConfiguredFeature", "DIRECT_CODEC");
            int decoded = 0;
            for (ResourceLocation id : configured.keySet()) {
                JsonObject src = json(server, CONFIGURED, id.toString());
                ConfiguredFeature<?, ?> mine = configured.get(id);
                String type = src.get("type").getAsString();
                check(out, id + " feature is Paper's", featureRegistry.get(new ResourceLocation(type)), mine.feature());
                Object paper = direct.parse(ops, src).getOrThrow(false, bad -> { });
                check(out, id + " config", direct.encodeStart(ops, paper).getOrThrow(false, bad -> { }), direct.encodeStart(ops, mine).getOrThrow(false, bad -> { }));
                decoded++;
            }
            check(out, "configs decoded", configured.keySet().size(), decoded);
            // 처리 목록 레지스트리(화석이 이름으로 가리킨다): 서버 JSON 전부를 Paper 코덱으로 — 다시 쓴 JSON 이 같다
            var processorLists = NmsWorldgen.processorLists();
            Codec<Object> processorCodec = staticField("net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType", "DIRECT_CODEC");
            check(out, "processor list ids", server.api().gameRegistries().worldgen("minecraft:worldgen/processor_list").keySet().stream().sorted().toList(),
                    processorLists.keySet().stream().map(ResourceLocation::toString).sorted().toList());
            for (ResourceLocation id : processorLists.keySet()) {
                JsonObject src = json(server, "minecraft:worldgen/processor_list", id.toString());
                check(out, id + " processors", processorCodec.encodeStart(ops, processorCodec.parse(ops, src).getOrThrow(false, bad -> { })).getOrThrow(false, bad -> { }),
                        processorCodec.encodeStart(ops, processorLists.get(id)).getOrThrow(false, bad -> { }));
            }
            Object fossil = configured.get(new ResourceLocation("minecraft:fossil_coal")).config();
            Holder<?> rot = (Holder<?>) fossil.getClass().getField("fossilProcessors").get(fossil);
            check(out, "fossil processors", "minecraft:fossil_rot", rot.unwrapKey().map(k -> k.location().toString()).orElse("?"));
            check(out, "fossil processors value is the registry's", processorLists.get(new ResourceLocation("minecraft:fossil_rot")), rot.value());
            Object moss = configured.get(new ResourceLocation("minecraft:moss_patch")).config();
            @SuppressWarnings("unchecked")
            Holder<PlacedFeature> mossVegetation = (Holder<PlacedFeature>) moss.getClass().getField("vegetationFeature").get(moss);
            String mossJson = NmsWorldgen.inlineJson(mossVegetation.value());
            check(out, "decoded inline placed feature is written for the server", true, mossJson != null && mossJson.contains("minecraft:moss_vegetation"));
            ConfiguredFeature<?, ?> iron = configured.get(new ResourceLocation("minecraft:ore_iron"));
            @SuppressWarnings({"unchecked", "rawtypes"})
            ConfiguredFeature<?, ?> pluginMade = new ConfiguredFeature(iron.feature(), iron.config());
            check(out, "plugin-made configured feature is written for the server",
                    direct.encodeStart(ops, direct.parse(ops, json(server, CONFIGURED, "minecraft:ore_iron")).getOrThrow(false, bad -> { })).getOrThrow(false, bad -> { }).toString(),
                    NmsWorldgen.inlineJson(pluginMade));

            // 7. 정의가 없는 바이옴 키는 EMPTY(서버도 장식하지 않는다) — 내장 데이터에 없는 이름으로 확인
            check(out, "unknown biome json", true, server.api().gameRegistries().worldgenJson("minecraft:worldgen/biome", "furnace_test:none").isEmpty());
        } finally {
            server.close();
        }
        return out;
    }
}
