package org.domi.furnace.compat.nms;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.structure.FurnaceStructure;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.domi.furnace.api.Furnace;

/**
 * 월드젠 레지스트리 shim(N2b-6): 설정된 지형지물·배치된 지형지물(배치 조건 포함, 2026-12-20)·구조물·설정된 카버, 바이옴 생성 설정의 재료. 항목 이름과 종류는 서버가 가진 월드젠 데이터({@code GameRegistries#worldgen})에서 읽는다 —
 * 키 목록은 바닐라 1.21.1 과 같다. 값은 식별용 껍데기다(종류별 {@link Feature} 객체·{@link PlacedFeature#feature()} 가 가리키는 같은 설정된 지형지물 손잡이).
 * 번호는 이름 순이다(바닐라는 데이터 팩 읽는 순서 — 지형지물·구조물은 번호를 쓰는 곳이 없다). 서버마다 한 번 만든다.
 */
public final class NmsWorldgen {

    private NmsWorldgen() {}

    private record Built(Furnace server, Registry<ConfiguredFeature<?, ?>> configured, Registry<PlacedFeature> placed) {}

    private record Structures(Furnace server, Registry<Structure> registry) {}

    private static volatile Built built;
    private static volatile Structures structures;

    private static Built built() {
        var server = Furnace.server();
        Built b = built;
        if (b != null && b.server == server) return b;
        synchronized (NmsWorldgen.class) {
            b = built;
            if (b != null && b.server == server) return b;
            var g = server.gameRegistries();

            NmsMappedRegistry<ConfiguredFeature<?, ?>> cf = new NmsMappedRegistry<>(Registries.CONFIGURED_FEATURE);
            for (Map.Entry<String, String> e : g.worldgen(CONFIGURED).entrySet()) {
                String id = e.getKey();
                cf.add(ResourceLocation.parse(id), serverConfigured(e.getValue(), "ConfiguredFeature(" + id + ")#config",
                        () -> json(g, CONFIGURED, id)));
            }

            NmsMappedRegistry<PlacedFeature> pf = new NmsMappedRegistry<>(Registries.PLACED_FEATURE);
            for (Map.Entry<String, String> e : g.worldgen("minecraft:worldgen/placed_feature").entrySet()) {
                String id = e.getKey();
                Holder<ConfiguredFeature<?, ?>> target = e.getValue().isEmpty() ? null : cf.get(ResourceLocation.parse(e.getValue())).orElse(null);
                if (target == null) {   // 설정된 지형지물을 바로 적은 배치된 지형지물
                    JsonElement f = json(g, PLACED, id).get("feature");
                    target = f != null && f.isJsonObject() ? Holder.direct(inlineConfigured(f.getAsJsonObject()))
                            : Holder.direct(new ConfiguredFeature<>(Feature.byType("minecraft:unknown"), null));
                }
                pf.add(ResourceLocation.parse(id), new PlacedFeature(target, placementOf(id)));
            }

            built = b = new Built(server, cf, pf);
            return b;
        }
    }

    public static Registry<ConfiguredFeature<?, ?>> configuredFeatures() { return built().configured; }

    public static Registry<PlacedFeature> placedFeatures() { return built().placed; }

    /** 그 월드의 생성기가 쓰는 장식 씨앗(furnace.yml {@code seeds.features})을 Paper 월드 설정의 표(설정된 지형지물 손잡이 → 씨앗)에 채운다. */
    public static void featureSeeds(org.domi.furnace.api.world.World world, it.unimi.dsi.fastutil.objects.Reference2LongMap<Object> into) {
        var seeds = NmsChunks.bridge().featureSeeds(world);
        if (seeds.isEmpty()) return;
        var registry = (NmsMappedRegistry<ConfiguredFeature<?, ?>>) configuredFeatures();
        seeds.forEach((name, seed) -> {
            ResourceLocation id = ResourceLocation.tryParse(name);
            if (id != null) registry.get(id).ifPresent(h -> into.put(h, seed.longValue()));
        });
    }

    /**
     * 구조물 레지스트리. 전체 껍데기가 있으면 서버의 구조물 JSON 을 Paper 코덱으로 풀어 바닐라와 같은 클래스(JigsawStructure 등)의 객체로 만든다. 생성은 전과
     * 같이 서버가 한다({@link NmsStructures#generate} 는 레지스트리 이름으로 찾는다). 코덱이 없거나 서버만 아는 꼴이면 종류 이름만 아는 {@link FurnaceStructure}.
     * 지형지물 레지스트리와 따로 만든다 — 직소 구조물을 풀 때 그 레지스트리들을 다시 묻는다.
     */
    public static Registry<Structure> structures() {
        var server = Furnace.server();
        Structures b = structures;
        if (b != null && b.server == server) return b.registry;
        synchronized (NmsWorldgen.class) {
            b = structures;
            if (b != null && b.server == server) return b.registry;
            var g = server.gameRegistries();
            NmsMappedRegistry<Structure> st = new NmsMappedRegistry<>(Registries.STRUCTURE);
            for (Map.Entry<String, String> e : g.worldgen(STRUCTURE).entrySet()) {
                Structure s = null;
                try {
                    s = NmsFeatureCodecs.decodeStructure(json(g, STRUCTURE, e.getKey()));
                } catch (RuntimeException | LinkageError ignored) {
                    // 축소 빌드(코덱 없음)나 Paper 코덱이 모르는 종류 — 이름만 아는 객체로
                }
                st.add(ResourceLocation.parse(e.getKey()), s != null ? s : new FurnaceStructure(e.getValue()));
            }
            structures = new Structures(server, st);
            return st;
        }
    }

    private static final String STRUCTURE = "minecraft:worldgen/structure";

    /**
     * 등록된 구조물의 설정(바닐라 {@code Structure.settings} — 바이옴·몹 덮어쓰기·생성 단계·지형 맞춤): 서버 생성기가 쓰는 구조물 JSON 그대로. 등록되지 않은
     * 구조물이면 null. 몹 덮어쓰기 값은 처음 읽을 때 Paper 코덱으로 푼다.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Structure.StructureSettings structureSettings(Structure structure) {
        ResourceLocation key = structures().getKey(structure);
        if (key == null) return null;
        String id = key.toString();
        try {
            JsonObject json = json(Furnace.server().gameRegistries(), STRUCTURE, id);
            JsonElement b = json.get("biomes");
            Registry<net.minecraft.world.level.biome.Biome> registry = NmsBiomes.registry();
            HolderSet<net.minecraft.world.level.biome.Biome> biomes;
            if (b.isJsonPrimitive() && b.getAsString().startsWith("#")) {
                biomes = NmsMappedRegistry.tagForRegistration(registry, net.minecraft.tags.TagKey.create(Registries.BIOME, ResourceLocation.parse(b.getAsString().substring(1))));
            } else {
                java.util.List<Holder<net.minecraft.world.level.biome.Biome>> holders = new java.util.ArrayList<>();
                for (JsonElement e : b.isJsonArray() ? b.getAsJsonArray() : single(b)) {
                    holders.add(registry.get(ResourceLocation.parse(e.getAsString())).orElseThrow(() -> new IllegalArgumentException("unknown biome " + e)));
                }
                biomes = HolderSet.direct(holders);
            }
            JsonObject spawns = json.has("spawn_overrides") ? json.getAsJsonObject("spawn_overrides") : new JsonObject();
            Map overrides = spawns.isEmpty() ? Map.of() : new LazyMap<Object, Object>("Structure#spawnOverrides(" + id + ")", () -> {
                Map<Object, Object> out = new java.util.LinkedHashMap<>();
                for (var category : net.minecraft.world.entity.MobCategory.values()) {
                    if (spawns.has(category.getName())) out.put(category, NmsFeatureCodecs.decodeSpawnOverride(spawns.getAsJsonObject(category.getName())));
                }
                return java.util.Collections.unmodifiableMap(out);
            });
            String adaptation = json.has("terrain_adaptation") ? json.get("terrain_adaptation").getAsString() : "none";
            return new Structure.StructureSettings(biomes, overrides, GenerationStep.Decoration.valueOf(json.get("step").getAsString().toUpperCase(java.util.Locale.ROOT)),
                    net.minecraft.world.level.levelgen.structure.TerrainAdjustment.valueOf(adaptation.toUpperCase(java.util.Locale.ROOT)));
        } catch (RuntimeException | LinkageError e) {
            throw unavailable("Structure#settings(" + id + ")", e);
        }
    }

    // ------------------------------------------------------------------ 바이옴 장식 다리(2026-12-20)

    private static final String CONFIGURED = "minecraft:worldgen/configured_feature";
    private static final String PLACED = "minecraft:worldgen/placed_feature";
    private static final String CARVER = "minecraft:worldgen/configured_carver";
    private static final String BIOME = "minecraft:worldgen/biome";

    private record Carvers(Furnace server, NmsMappedRegistry<ConfiguredWorldCarver<?>> registry) {}

    private static volatile Carvers carvers;

    /**
     * 설정된 카버 레지스트리(바닐라 {@code worldgen/configured_carver}): 서버 카버가 읽는 내장 JSON 을 Paper 객체로 옮긴 것, 이름 순.
     * 값은 처음 읽을 때 만든다(Paper 카버 클래스는 전체 껍데기라 — 없는 세계에서 읽으면 {@link UnsupportedNmsCall}).
     */
    public static Registry<ConfiguredWorldCarver<?>> configuredCarvers() {
        var server = Furnace.server();
        Carvers c = carvers;
        if (c != null && c.server == server) return c.registry;
        synchronized (NmsWorldgen.class) {
            c = carvers;
            if (c != null && c.server == server) return c.registry;
            NmsMappedRegistry<ConfiguredWorldCarver<?>> r = new NmsMappedRegistry<>(Registries.CONFIGURED_CARVER);
            var g = server.gameRegistries();
            r.fillOnFirstRead(reg -> {
                for (String id : g.worldgen(CARVER).keySet()) {
                    JsonObject json = json(g, CARVER, id);
                    ConfiguredWorldCarver<?> value;
                    try {
                        value = NmsWorldgenJson.carver(json);
                    } catch (RuntimeException | LinkageError e) {
                        throw unavailable("ConfiguredWorldCarver(" + id + ")", e);
                    }
                    reg.add(ResourceLocation.parse(id), value);
                }
            });
            carvers = c = new Carvers(server, r);
            return r;
        }
    }

    /** 바닐라 {@code Registries.PROCESSOR_LIST}(손 Registries 에는 없는 칸 — 같은 이름의 키). */
    public static final net.minecraft.resources.ResourceKey<Registry<Object>> PROCESSOR_LIST =
            net.minecraft.resources.ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace("worldgen/processor_list"));

    private static final String PROCESSORS = "minecraft:worldgen/processor_list";

    private record Processors(Furnace server, NmsMappedRegistry<Object> registry) {}

    private static volatile Processors processors;

    /**
     * 구조물 처리 목록 레지스트리(바닐라 {@code worldgen/processor_list} — 화석 설정·구조물 조각이 이름으로 가리킨다): 서버 내장 JSON 을 Paper 코덱으로
     * 푼 {@code StructureProcessorList}, 이름 순. 처리기 종류가 수십 가지라 손으로 옮기지 않고 Paper 코덱을 쓴다 — 코덱 라이브러리(DataFixerUpper)가
     * 없는 서버에서 값을 읽으면 {@link UnsupportedNmsCall}. 이름 목록은 늘 있다.
     */
    public static Registry<Object> processorLists() {
        var server = Furnace.server();
        Processors c = processors;
        if (c != null && c.server == server) return c.registry;
        synchronized (NmsWorldgen.class) {
            c = processors;
            if (c != null && c.server == server) return c.registry;
            NmsMappedRegistry<Object> r = new NmsMappedRegistry<>(PROCESSOR_LIST);
            var g = server.gameRegistries();
            r.fillOnFirstRead(reg -> {
                if (!NmsDfu.visible()) {
                    throw new UnsupportedNmsCall("Registry(worldgen/processor_list)",
                            "reading structure processor lists needs the DataFixerUpper library, which the server attaches only when a plugin uses it");
                }
                for (String id : g.worldgen(PROCESSORS).keySet()) {
                    Object value;
                    try {
                        value = NmsFeatureCodecs.decodeProcessorList(json(g, PROCESSORS, id));
                    } catch (RuntimeException | LinkageError e) {
                        throw unavailable("StructureProcessorList(" + id + ")", e);
                    }
                    reg.add(ResourceLocation.parse(id), value);
                }
            });
            processors = c = new Processors(server, r);
            return r;
        }
    }

    /** 배치된 지형지물 하나의 배치 조건 — 처음 읽을 때 서버 JSON 의 {@code placement} 를 옮긴다. */
    private static java.util.List<PlacementModifier> placementOf(String id) {
        var g = Furnace.server().gameRegistries();
        return new LazyList<>("PlacedFeature#placement(" + id + ")", () -> NmsWorldgenJson.placement(json(g, PLACED, id).getAsJsonArray("placement")));
    }

    /**
     * 바이옴의 장식 단계별 배치된 지형지물 묶음(바닐라 {@code BiomeGenerationSettings.features}) — 서버 생성기가 쓰는 내장 바이옴 JSON 그대로.
     * 이름은 배치된 지형지물 레지스트리 손잡이, 직접 적은 것은 직접 손잡이. 서버에 정의가 없는 바이옴이면 null(호출하는 쪽이 EMPTY).
     */
    public static java.util.List<HolderSet<PlacedFeature>> biomeFeatures(String biome) {
        var g = Furnace.server().gameRegistries();
        JsonObject json = g.worldgenJson(BIOME, biome).map(t -> JsonParser.parseString(t).getAsJsonObject()).orElse(null);
        if (json == null) return null;
        var placed = placedFeatures();
        java.util.List<HolderSet<PlacedFeature>> steps = new java.util.ArrayList<>();
        JsonArray features = json.has("features") ? json.getAsJsonArray("features") : new JsonArray();
        for (JsonElement step : features) {
            java.util.List<Holder<PlacedFeature>> holders = new java.util.ArrayList<>();
            for (JsonElement f : step.isJsonArray() ? step.getAsJsonArray() : single(step)) {
                if (f.isJsonPrimitive()) {
                    String id = f.getAsString();
                    holders.add(placed.get(ResourceLocation.parse(id)).orElseThrow(
                            () -> new UnsupportedNmsCall("Biome#getGenerationSettings(" + biome + ")", "unknown placed feature " + id)));
                } else {
                    holders.add(Holder.direct(inlinePlaced(f.getAsJsonObject())));
                }
            }
            steps.add(HolderSet.direct(holders));
        }
        return java.util.List.copyOf(steps);
    }

    /** 바이옴의 카버 묶음(바닐라 {@code BiomeGenerationSettings.carvers}) — 처음 읽을 때 만든다(카버 값은 전체 껍데기). 정의가 없으면 null. */
    public static HolderSet<ConfiguredWorldCarver<?>> biomeCarvers(String biome) {
        var g = Furnace.server().gameRegistries();
        JsonObject json = g.worldgenJson(BIOME, biome).map(t -> JsonParser.parseString(t).getAsJsonObject()).orElse(null);
        if (json == null) return null;
        JsonElement v = json.has("carvers") ? json.get("carvers") : new JsonArray();
        return new LazyHolderSet<>("Biome#getGenerationSettings(" + biome + ").carvers", () -> {
            var registry = configuredCarvers();
            if (v.isJsonPrimitive() && v.getAsString().startsWith("#")) {
                return NmsMappedRegistry.tagForRegistration(registry, net.minecraft.tags.TagKey.create(Registries.CONFIGURED_CARVER, ResourceLocation.parse(v.getAsString().substring(1))));
            }
            java.util.List<Holder<ConfiguredWorldCarver<?>>> holders = new java.util.ArrayList<>();
            for (JsonElement id : v.isJsonArray() ? v.getAsJsonArray() : single(v)) {
                holders.add(id.isJsonPrimitive()
                        ? registry.get(ResourceLocation.parse(id.getAsString())).orElseThrow(() -> new IllegalArgumentException("unknown carver " + id))
                        : Holder.direct(NmsWorldgenJson.carver(id.getAsJsonObject())));
            }
            return HolderSet.direct(holders);
        });
    }

    /**
     * 바로 적은(이름 없는) 배치된 지형지물 — 바이옴 JSON·설정 안의 하위 지형지물. 설정된 지형지물도 바로 적었으면 {@link #inlineConfigured}.
     * 만든 객체의 JSON 글을 기억해 {@link PlacedFeature#place} 가 서버에 그 글로 놓게 한다({@link #inlineJson}).
     */
    private static PlacedFeature inlinePlaced(JsonObject json) {
        JsonElement f = json.get("feature");
        Holder<ConfiguredFeature<?, ?>> target = f.isJsonPrimitive()
                ? configuredFeatures().get(ResourceLocation.parse(f.getAsString())).map(h -> (Holder<ConfiguredFeature<?, ?>>) h).orElse(null)
                : Holder.direct(inlineConfigured(f.getAsJsonObject()));
        if (target == null) throw new IllegalArgumentException("unknown configured feature " + f);
        JsonArray placement = json.has("placement") ? json.getAsJsonArray("placement") : new JsonArray();
        PlacedFeature p = new PlacedFeature(target, new LazyList<>("PlacedFeature#placement(inline)", () -> NmsWorldgenJson.placement(placement)));
        INLINE_JSON.put(p, json.toString());
        return p;
    }

    /** 바로 적은(이름 없는) 설정된 지형지물 — 종류와(옮기는 종류면) 처음 읽을 때 만드는 설정. JSON 글을 기억한다. */
    private static ConfiguredFeature<?, ?> inlineConfigured(JsonObject json) {
        String type = json.has("type") ? json.get("type").getAsString() : "minecraft:unknown";
        ConfiguredFeature<?, ?> c = serverConfigured(type, "ConfiguredFeature(inline " + type + ")#config", () -> json);
        INLINE_JSON.put(c, json.toString());
        return c;
    }

    /**
     * 서버 데이터의 설정된 지형지물 하나(설정은 처음 읽을 때). 무작위 조각·선택기({@link NmsWorldgenJson#CONFIG_TYPES})는 손 번역기 — 하위 배치된
     * 지형지물의 JSON 을 기억해 서버가 놓게 한다. 나머지 종류는 Paper 의 설정 코덱으로 푼다(Paper 가 같은 JSON 을 읽는 그 코덱 — 코덱 라이브러리
     * DataFixerUpper 가 붙은 서버에서만. 없으면 설정은 {@link UnsupportedNmsCall}). 선택기 셋이 아닌 종류는 바닐라에서 하위 지형지물이 없어
     * getFeatures 는 설정 없이 자기 하나다.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ConfiguredFeature<?, ?> serverConfigured(String type, String what, java.util.function.Supplier<JsonObject> configured) {
        Feature feature = Feature.byType(type);
        boolean leaf = !NmsWorldgenJson.SELECTOR_TYPES.contains(type);
        boolean hand = NmsWorldgenJson.CONFIG_TYPES.contains(type);
        java.util.function.Supplier<net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration> lazy = () -> {
            if (!hand && !NmsDfu.visible()) {
                throw new UnsupportedNmsCall(what, "reading the configuration of " + type
                        + " needs the DataFixerUpper library, which the server attaches only when a plugin uses it");
            }
            try {
                return hand ? NmsWorldgenJson.featureConfig(type, configOf(configured.get()), NmsWorldgen::placedHolder, NmsWorldgen::placedSet)
                        : NmsFeatureCodecs.decodeConfig(feature, configured.get());
            } catch (UnsupportedNmsCall e) {
                throw e;
            } catch (RuntimeException | LinkageError e) {
                throw unavailable(what, e);
            }
        };
        return ConfiguredFeature.furnaceServer(feature, (java.util.function.Supplier) lazy, leaf);
    }

    private static JsonObject configOf(JsonObject configured) {
        return configured.has("config") ? configured.getAsJsonObject("config") : new JsonObject();
    }

    /** 하위 배치된 지형지물 하나(바닐라 PlacedFeature.CODEC: 이름 → 레지스트리 손잡이, 바로 적은 것 → 직접 손잡이). */
    private static Holder<PlacedFeature> placedHolder(JsonElement e) {
        if (e.isJsonPrimitive()) {
            String id = e.getAsString();
            return placedFeatures().get(ResourceLocation.parse(id)).map(h -> (Holder<PlacedFeature>) h)
                    .orElseThrow(() -> new IllegalArgumentException("unknown placed feature " + id));
        }
        return Holder.direct(inlinePlaced(e.getAsJsonObject()));
    }

    /** 하위 배치된 지형지물 묶음(바닐라 PlacedFeature.LIST_CODEC: 태그 "#…", 목록, 하나). */
    private static HolderSet<PlacedFeature> placedSet(JsonElement e) {
        if (e.isJsonPrimitive() && e.getAsString().startsWith("#")) {
            return NmsMappedRegistry.tagForRegistration(placedFeatures(), net.minecraft.tags.TagKey.create(Registries.PLACED_FEATURE, ResourceLocation.parse(e.getAsString().substring(1))));
        }
        java.util.List<Holder<PlacedFeature>> holders = new java.util.ArrayList<>();
        for (JsonElement x : e.isJsonArray() ? e.getAsJsonArray() : single(e)) holders.add(placedHolder(x));
        return HolderSet.direct(holders);
    }

    /** 바로 적은 배치된·설정된 지형지물 객체 → 그 JSON 글(같은 객체만 — 값이 같은 다른 객체는 모른다). 약한 열쇠라 객체가 버려지면 같이 사라진다. */
    private static final java.util.Map<Object, String> INLINE_JSON = new com.google.common.collect.MapMaker().weakKeys().makeMap();

    /**
     * 서버에 넘길 JSON 글(서버 {@code FeatureInternals#placeNow} 가 받는 꼴): 서버 데이터에 바로 적힌 지형지물이면 그 글, 아니면 코덱 라이브러리가
     * 있을 때 Paper 코덱으로 쓴 글. 쓸 수 없으면 null.
     */
    public static String inlineJson(Object feature) {
        if (feature == null) return null;
        String json = INLINE_JSON.get(feature);
        if (json != null || !NmsDfu.visible()) return json;
        // 서버가 이름을 모르는 다른 객체(Paper 코덱으로 푼 설정 속 하위 지형지물, 플러그인이 만든 것): Paper 코덱으로 써 본다
        try {
            if (feature instanceof PlacedFeature p) return NmsFeatureCodecs.encodePlaced(p);
            if (feature instanceof ConfiguredFeature<?, ?> c) return NmsFeatureCodecs.encodeConfigured(c);
        } catch (LinkageError e) {
            NmsDfu.markBroken(e);
        }
        return null;
    }

    private static JsonArray single(JsonElement e) {
        JsonArray a = new JsonArray();
        a.add(e);
        return a;
    }

    private static JsonObject json(org.domi.furnace.api.registry.GameRegistries g, String registry, String id) {
        return JsonParser.parseString(g.worldgenJson(registry, id)
                .orElseThrow(() -> new IllegalStateException("the server has no " + registry + " entry " + id))).getAsJsonObject();
    }

    private static UnsupportedNmsCall unavailable(String what, Throwable cause) {
        String why = cause instanceof LinkageError
                ? "the Paper worldgen classes are not loaded (" + cause + ")"
                : "the server's worldgen data could not be read as Paper objects: " + cause.getMessage();
        UnsupportedNmsCall e = new UnsupportedNmsCall(what, why);
        e.initCause(cause);
        return e;
    }

    /** 처음 읽을 때 만드는 목록(만들지 못하면 읽을 때마다 {@link UnsupportedNmsCall}). 바꿀 수 없다(바닐라 코덱의 목록처럼). */
    private static final class LazyList<E> extends java.util.AbstractList<E> implements java.util.RandomAccess {
        private final String what;
        private java.util.function.Supplier<java.util.List<E>> source;
        private volatile java.util.List<E> value;

        LazyList(String what, java.util.function.Supplier<java.util.List<E>> source) {
            this.what = what;
            this.source = source;
        }

        private java.util.List<E> value() {
            java.util.List<E> v = value;
            if (v != null) return v;
            synchronized (this) {
                if (value == null) {
                    try {
                        value = source.get();
                    } catch (UnsupportedNmsCall e) {
                        throw e;
                    } catch (RuntimeException | LinkageError e) {
                        throw unavailable(what, e);
                    }
                    source = null;
                }
                return value;
            }
        }

        @Override
        public E get(int index) { return value().get(index); }

        @Override
        public int size() { return value().size(); }
    }

    /** 처음 읽을 때 만드는 손잡이 묶음(만들지 못하면 읽을 때마다 {@link UnsupportedNmsCall}). */
    static final class LazyHolderSet<T> implements HolderSet<T> {
        private final String what;
        private java.util.function.Supplier<HolderSet<T>> source;
        private volatile HolderSet<T> value;

        LazyHolderSet(String what, java.util.function.Supplier<HolderSet<T>> source) {
            this.what = what;
            this.source = source;
        }

        private HolderSet<T> value() {
            HolderSet<T> v = value;
            if (v != null) return v;
            synchronized (this) {
                if (value == null) {
                    try {
                        value = source.get();
                    } catch (UnsupportedNmsCall e) {
                        throw e;
                    } catch (RuntimeException | LinkageError e) {
                        throw unavailable(what, e);
                    }
                    source = null;
                }
                return value;
            }
        }

        @Override
        public java.util.stream.Stream<Holder<T>> stream() { return value().stream(); }

        @Override
        public int size() { return value().size(); }

        @Override
        public boolean isBound() { return value().isBound(); }

        @Override
        public com.mojang.datafixers.util.Either<net.minecraft.tags.TagKey<T>, java.util.List<Holder<T>>> unwrap() { return value().unwrap(); }

        @Override
        public java.util.Optional<Holder<T>> getRandomElement(net.minecraft.util.RandomSource random) { return value().getRandomElement(random); }

        @Override
        public boolean canSerializeIn(net.minecraft.core.HolderOwner<T> owner) { return value().canSerializeIn(owner); }

        @Override
        public Holder<T> get(int index) { return value().get(index); }

        @Override
        public boolean contains(Holder<T> holder) { return value().contains(holder); }

        @Override
        public java.util.Optional<net.minecraft.tags.TagKey<T>> unwrapKey() { return value().unwrapKey(); }

        @Override
        public java.util.Iterator<Holder<T>> iterator() { return value().iterator(); }
    }

    /** 처음 읽을 때 만드는 지도(만들지 못하면 읽을 때마다 {@link UnsupportedNmsCall}). */
    static final class LazyMap<K, V> extends java.util.AbstractMap<K, V> {
        private final String what;
        private java.util.function.Supplier<java.util.Map<K, V>> source;
        private volatile java.util.Map<K, V> value;

        LazyMap(String what, java.util.function.Supplier<java.util.Map<K, V>> source) {
            this.what = what;
            this.source = source;
        }

        private java.util.Map<K, V> value() {
            java.util.Map<K, V> v = value;
            if (v != null) return v;
            synchronized (this) {
                if (value == null) {
                    try {
                        value = source.get();
                    } catch (UnsupportedNmsCall e) {
                        throw e;
                    } catch (RuntimeException | LinkageError e) {
                        throw unavailable(what, e);
                    }
                    source = null;
                }
                return value;
            }
        }

        @Override
        public V get(Object key) { return value().get(key); }

        @Override
        public boolean containsKey(Object key) { return value().containsKey(key); }

        @Override
        public java.util.Set<Entry<K, V>> entrySet() { return value().entrySet(); }
    }
}
