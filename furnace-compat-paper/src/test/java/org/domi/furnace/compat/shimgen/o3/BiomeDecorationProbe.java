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
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsWorldgen;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 바이옴 장식 다리(2026-12-20) — shim 쪽. {@link BiomeDecorationShellTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다.
 * 정답기는 Paper 코덱이다: 서버 내장 JSON 을 Paper 코덱으로 푼 객체와 손 번역기({@code NmsWorldgenJson})가 만든 객체를 같은 Paper 코덱으로 다시 써서 견준다
 * — 종류·값·기본값이 하나라도 다르면 쓴 JSON 이 다르다. 그리고 바이옴 생성 설정의 칸(장식 단계·카버)이 내장 바이옴 JSON 의 이름과 같은지,
 * 설정 값이 아직 없는 꽃 목록은 거짓으로 비지 않고 UnsupportedNmsCall 인지 본다.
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
                    PlacementModifier paper = modifier.parse(ops, src.get(i)).getOrThrow();
                    check(out, id + " placement " + i, modifier.encodeStart(ops, paper).getOrThrow(), modifier.encodeStart(ops, mine.get(i)).getOrThrow());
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
                ConfiguredWorldCarver<?> paper = carver.parse(ops, src).getOrThrow();
                check(out, id + " carver", carver.encodeStart(ops, paper).getOrThrow(), carver.encodeStart(ops, carvers.get(id)).getOrThrow());
            }

            // 3. 들판 바이옴의 생성 설정: 장식 단계마다 내장 JSON 의 이름 순서 그대로, 카버는 공기 단계에 셋
            Biome plains = RegistryAccess.SERVER.registryOrThrow(Registries.BIOME).get(ResourceLocation.parse("minecraft:plains"));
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
            PlacedFeature lavaLake = placed.get(ResourceLocation.parse("minecraft:lake_lava_underground"));
            PlacedFeature endSpike = placed.get(ResourceLocation.parse("minecraft:end_spike"));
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

            // 4. 꽃 목록: 등록된 설정된 지형지물의 설정 값이 아직 없어 거짓으로 비지 않고 UnsupportedNmsCall
            String flowers;
            try {
                lookup.findVirtual(BiomeGenerationSettings.class, "getFlowerFeatures", MethodType.methodType(List.class)).invoke(settings);
                flowers = "returned";
            } catch (Throwable t) {
                flowers = t.getClass().getSimpleName();
            }
            check(out, "plains flowers", "UnsupportedNmsCall", flowers);

            // 5. 정의가 없는 바이옴 키는 EMPTY(서버도 장식하지 않는다) — 내장 데이터에 없는 이름으로 확인
            check(out, "unknown biome json", true, server.api().gameRegistries().worldgenJson("minecraft:worldgen/biome", "furnace_test:none").isEmpty());
        } finally {
            server.close();
        }
        return out;
    }
}
