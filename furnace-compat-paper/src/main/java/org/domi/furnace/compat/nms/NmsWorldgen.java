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

    private record Built(Furnace server, Registry<ConfiguredFeature<?, ?>> configured, Registry<PlacedFeature> placed, Registry<Structure> structures) {}

    private static volatile Built built;

    private static Built built() {
        var server = Furnace.server();
        Built b = built;
        if (b != null && b.server == server) return b;
        synchronized (NmsWorldgen.class) {
            b = built;
            if (b != null && b.server == server) return b;
            var g = server.gameRegistries();

            NmsMappedRegistry<ConfiguredFeature<?, ?>> cf = new NmsMappedRegistry<>(Registries.CONFIGURED_FEATURE);
            for (Map.Entry<String, String> e : g.worldgen("minecraft:worldgen/configured_feature").entrySet()) {
                cf.add(ResourceLocation.parse(e.getKey()), new ConfiguredFeature<>(Feature.byType(e.getValue()), null));
            }

            NmsMappedRegistry<PlacedFeature> pf = new NmsMappedRegistry<>(Registries.PLACED_FEATURE);
            for (Map.Entry<String, String> e : g.worldgen("minecraft:worldgen/placed_feature").entrySet()) {
                Holder<ConfiguredFeature<?, ?>> target = e.getValue().isEmpty() ? null : cf.getHolder(ResourceLocation.parse(e.getValue())).orElse(null);
                if (target == null) target = Holder.direct(new ConfiguredFeature<>(Feature.byType("minecraft:unknown"), null));   // 직접 적은 지형지물
                String id = e.getKey();
                pf.add(ResourceLocation.parse(id), new PlacedFeature(target, placementOf(id)));
            }

            NmsMappedRegistry<Structure> st = new NmsMappedRegistry<>(Registries.STRUCTURE);
            for (Map.Entry<String, String> e : g.worldgen("minecraft:worldgen/structure").entrySet()) {
                st.add(ResourceLocation.parse(e.getKey()), new FurnaceStructure(e.getValue()));
            }
            built = b = new Built(server, cf, pf, st);
            return b;
        }
    }

    public static Registry<ConfiguredFeature<?, ?>> configuredFeatures() { return built().configured; }

    public static Registry<PlacedFeature> placedFeatures() { return built().placed; }

    public static Registry<Structure> structures() { return built().structures; }

    // ------------------------------------------------------------------ 바이옴 장식 다리(2026-12-20)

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
                    holders.add(placed.getHolder(ResourceLocation.parse(id)).orElseThrow(
                            () -> new UnsupportedNmsCall("Biome#getGenerationSettings(" + biome + ")", "unknown placed feature " + id)));
                } else {
                    holders.add(Holder.direct(inlinePlaced(f.getAsJsonObject())));
                }
            }
            steps.add(HolderSet.direct(holders));
        }
        return java.util.List.copyOf(steps);
    }

    /** 바이옴의 카버 단계별 묶음(바닐라 {@code BiomeGenerationSettings.carvers}) — 처음 읽을 때 만든다(카버 값은 전체 껍데기). 정의가 없으면 null. */
    public static java.util.Map<GenerationStep.Carving, HolderSet<ConfiguredWorldCarver<?>>> biomeCarvers(String biome) {
        var g = Furnace.server().gameRegistries();
        JsonObject json = g.worldgenJson(BIOME, biome).map(t -> JsonParser.parseString(t).getAsJsonObject()).orElse(null);
        if (json == null) return null;
        JsonObject map = json.has("carvers") ? json.getAsJsonObject("carvers") : new JsonObject();
        return new LazyMap<>("Biome#getGenerationSettings(" + biome + ").carvers", () -> {
            var registry = configuredCarvers();
            java.util.Map<GenerationStep.Carving, HolderSet<ConfiguredWorldCarver<?>>> out = new java.util.LinkedHashMap<>();
            for (var e : map.entrySet()) {
                JsonElement v = e.getValue();
                HolderSet<ConfiguredWorldCarver<?>> set;
                if (v.isJsonPrimitive() && v.getAsString().startsWith("#")) {
                    set = registry.getOrCreateTag(net.minecraft.tags.TagKey.create(Registries.CONFIGURED_CARVER, ResourceLocation.parse(v.getAsString().substring(1))));
                } else {
                    java.util.List<Holder<ConfiguredWorldCarver<?>>> holders = new java.util.ArrayList<>();
                    for (JsonElement id : v.isJsonArray() ? v.getAsJsonArray() : single(v)) {
                        holders.add(id.isJsonPrimitive()
                                ? registry.getHolder(ResourceLocation.parse(id.getAsString())).orElseThrow(() -> new IllegalArgumentException("unknown carver " + id))
                                : Holder.direct(NmsWorldgenJson.carver(id.getAsJsonObject())));
                    }
                    set = HolderSet.direct(holders);
                }
                out.put(NmsWorldgenJson.carving(e.getKey()), set);
            }
            return com.google.common.collect.ImmutableMap.copyOf(out);
        });
    }

    /** 바이옴 JSON 안에 직접 적은 배치된 지형지물(설정된 지형지물도 직접 적었으면 종류만 아는 직접 손잡이 — 기존 레지스트리 규칙과 같다). */
    private static PlacedFeature inlinePlaced(JsonObject json) {
        JsonElement f = json.get("feature");
        Holder<ConfiguredFeature<?, ?>> target = f.isJsonPrimitive()
                ? configuredFeatures().getHolder(ResourceLocation.parse(f.getAsString())).map(h -> (Holder<ConfiguredFeature<?, ?>>) h).orElse(null)
                : null;
        if (target == null) {
            String type = f.isJsonObject() && f.getAsJsonObject().has("type") ? f.getAsJsonObject().get("type").getAsString() : "minecraft:unknown";
            target = Holder.direct(new ConfiguredFeature<>(Feature.byType(type), null));
        }
        JsonArray placement = json.has("placement") ? json.getAsJsonArray("placement") : new JsonArray();
        return new PlacedFeature(target, new LazyList<>("PlacedFeature#placement(inline)", () -> NmsWorldgenJson.placement(placement)));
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

    /** 처음 읽을 때 만드는 지도(만들지 못하면 읽을 때마다 {@link UnsupportedNmsCall}). */
    private static final class LazyMap<K, V> extends java.util.AbstractMap<K, V> {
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
