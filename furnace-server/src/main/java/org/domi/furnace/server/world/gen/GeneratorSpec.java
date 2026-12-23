// 차원 생성기 정의(LevelStem.generator) — 데이터 팩의 dimension/<차원>.json 이나 level.dat 이 적은 노이즈 설정과 바이옴 원천을 생성기가 쓰는 꼴로 푼다.
//  - 바닐라 WorldDimensions.bake: 팩의 차원 정의가 level.dat 보다 먼저다(플러그인이 만드는 월드도 같은 환경의 정의를 쓴다 — CraftServer.createWorld).
//  - 정의가 없으면 이 객체도 없고, 생성기는 바닐라 프리셋 그대로다.
package org.domi.furnace.server.world.gen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.registry.RegistrySet;

/**
 * settingsId: 노이즈 설정 이름. inlineSettings: 이름 대신 바로 적은 노이즈 설정(없으면 null). flat: 평지 생성기면 그 설정(그때 biomes 는 null).
 */
public record GeneratorSpec(String settingsId, JsonObject inlineSettings, Biomes biomes, NoiseWorldSource.FlatSpec flat) {

    /**
     * 바이옴 원천. params 는 biome_parameters 형식의 목록(checkerboard·the_end 는 biome 만), scale 은 checkerboard 의 칸 크기, source 는 정의에 적힌 그대로의 biome_source.
     */
    record Biomes(Kind kind, JsonArray params, int scale, JsonObject source) {
        enum Kind { MULTI_NOISE, CHECKERBOARD, THE_END }
    }

    private static final String BIOME = "minecraft:worldgen/biome";
    private static final String[] AXES = {"temperature", "humidity", "continentalness", "erosion", "depth", "weirdness"};

    /** 데이터 팩이 정의한 그 차원의 생성기. 정의가 없거나 쓸 수 없으면(이유를 알린다) null. */
    static GeneratorSpec fromPacks(NoiseWorldSource.Dimension dim, WorldgenData data, RegistrySet registries) {
        WorldgenPacks packs = data.packs();
        WorldgenPacks.Item it = packs.item(WorldgenPacks.Kind.DIMENSION, ResourceId.parse(dim.levelId));
        if (it == null) return null;
        try {
            return parse(dim.levelId, it.json().getAsJsonObject().getAsJsonObject("generator"), data, registries);
        } catch (RuntimeException e) {
            packs.reject(it, WorldgenPacks.Kind.DIMENSION, String.valueOf(e.getMessage()));
            return null;
        }
    }

    /** 팩에 그 차원의 정의가 있는가. */
    public static boolean definedByPack(NoiseWorldSource.Dimension dim) {
        return WorldgenPacks.current().item(WorldgenPacks.Kind.DIMENSION, ResourceId.parse(dim.levelId)) != null;
    }

    /** level.dat 의 생성기 compound. 읽지 못하면 IllegalArgumentException. */
    public static GeneratorSpec fromLevelDat(NoiseWorldSource.Dimension dim, NbtCompound generator, RegistrySet registries) {
        return fromStem(dim.levelId, generator, registries);
    }

    /** 차원 levelKey 의 생성기 compound(level.dat 이나 {@link #stemNbt} 의 generator). 읽지 못하면 IllegalArgumentException. */
    public static GeneratorSpec fromStem(String levelKey, NbtCompound generator, RegistrySet registries) {
        try {
            return parse(levelKey, WorldgenPacks.normalize(json(generator)).getAsJsonObject(),
                    WorldgenData.load("worldgen/" + org.domi.furnace.api.GameVersion.RESOURCE_TAG), registries);
        } catch (IllegalStateException | ClassCastException | NullPointerException | UnsupportedOperationException e) {
            throw new IllegalArgumentException("malformed generator: " + e.getMessage(), e);
        }
    }

    static GeneratorSpec parse(String levelKey, JsonObject generator, WorldgenData data, RegistrySet registries) {
        if (generator == null) throw new IllegalArgumentException("No key generator");
        String type = generator.has("type") ? id(generator.get("type")) : "";
        switch (type) {
            case "minecraft:noise" -> { }
            case "minecraft:flat" -> {
                NoiseWorldSource.FlatSpec flat = SuperflatWorldSource.flatSpecOf(SuperflatWorldSource.settingsNbt(generator.getAsJsonObject("settings")));
                // 이름공간을 적지 않은 블록도 minecraft 다
                return new GeneratorSpec("minecraft:overworld", null, null,
                        new NoiseWorldSource.FlatSpec(flat.layers().stream().map(l -> new SuperflatWorldSource.Layer(ResourceId.parse(l.block()).toString(), l.height())).toList(), known(flat.biome(), registries), flat.features(), flat.lakes(), flat.structureOverrides()));
            }
            default -> throw new IllegalArgumentException("unsupported generator type " + type);
        }
        Biomes biomes = biomes(generator.getAsJsonObject("biome_source"), data, registries);
        JsonElement settings = generator.get("settings");
        if (settings == null) throw new IllegalArgumentException("No key settings");
        if (settings.isJsonObject()) return new GeneratorSpec("furnace:inline/" + levelKey.replace(':', '/'), settings.getAsJsonObject(), biomes, null);
        String settingsId = id(settings);
        if (!data.hasNoiseSettings(settingsId)) throw new IllegalArgumentException("unknown noise settings " + settingsId);
        return new GeneratorSpec(settingsId, null, biomes, null);
    }

    private static Biomes biomes(JsonObject source, WorldgenData data, RegistrySet registries) {
        if (source == null) throw new IllegalArgumentException("No key biome_source");
        String type = source.has("type") ? id(source.get("type")) : "";
        return switch (type) {
            case "minecraft:multi_noise" -> {
                JsonArray params = source.has("preset") ? preset(id(source.get("preset")), data) : points(source.getAsJsonArray("biomes"), data, registries);
                if (params.isEmpty()) throw new IllegalArgumentException("no usable biome in the biome source");
                yield new Biomes(Biomes.Kind.MULTI_NOISE, params, 0, source);
            }
            case "minecraft:fixed" -> new Biomes(Biomes.Kind.MULTI_NOISE, NoiseWorldSource.fixedBiomeParameters(known(id(source.get("biome")), registries)), 0, source);
            case "minecraft:the_end" -> new Biomes(Biomes.Kind.THE_END, NoiseWorldSource.endBiomeList(), 0, source);
            case "minecraft:checkerboard" -> {
                JsonArray list = new JsonArray();
                for (String b : biomeSet(source.get("biomes"))) {
                    JsonObject o = new JsonObject();
                    o.addProperty("biome", known(b, registries));
                    list.add(o);
                }
                if (list.isEmpty()) throw new IllegalArgumentException("no biome in the checkerboard biome source");
                int scale = source.has("scale") ? source.get("scale").getAsInt() : 2;
                if (scale < 0 || scale > 62) throw new IllegalArgumentException("checkerboard scale " + scale + " is outside 0..62");
                yield new Biomes(Biomes.Kind.CHECKERBOARD, list, scale, source);
            }
            default -> throw new IllegalArgumentException("unsupported biome source type " + type);
        };
    }

    /** multi_noise 프리셋 이름 → 파라미터 목록. 팩이 그 이름을 다른 프리셋으로 이었으면 따라간다. */
    private static JsonArray preset(String id, WorldgenData data) {
        WorldgenPacks.Item it = data.packs().item(WorldgenPacks.Kind.PARAMETER_LIST, ResourceId.parse(id));
        String preset = it != null ? id(it.json().getAsJsonObject().get("preset")) : id;
        for (NoiseWorldSource.Dimension d : NoiseWorldSource.Dimension.values()) {
            if (d.biomeParameters != null && preset.equals(d == NoiseWorldSource.Dimension.OVERWORLD ? "minecraft:overworld" : "minecraft:nether")) {
                return data.resourceArray(d.biomeParameters);
            }
        }
        throw new IllegalArgumentException("unknown biome parameter list " + id);
    }

    /** Climate.ParameterList 코덱의 목록 → biome_parameters 형식(양자화한 정수). 레지스트리에 없는 바이옴은 알리고 뺀다. */
    private static JsonArray points(JsonArray in, WorldgenData data, RegistrySet registries) {
        if (in == null) throw new IllegalArgumentException("No key preset or biomes");
        JsonArray out = new JsonArray(in.size());
        for (JsonElement el : in) {
            JsonObject e = el.getAsJsonObject(), p = e.getAsJsonObject("parameters"), o = new JsonObject();
            String biome = id(e.get("biome"));
            if (registries.indexOf(BIOME, biome) < 0) {
                data.packs().warnOnce("biome-source " + biome, () -> Lang.t("worldgen-packs.source-biome-missing", biome));
                continue;
            }
            o.addProperty("biome", biome);
            for (String k : AXES) o.add(k, range(p.get(k)));
            o.addProperty("offset", BiomeSampler.quantize(p.get("offset").getAsFloat()));
            out.add(o);
        }
        return out;
    }

    /** Climate.Parameter 코덱(ExtraCodecs.intervalCodec): 숫자 하나, [최소, 최대], {"min", "max"}. */
    private static JsonArray range(JsonElement e) {
        if (e == null) throw new IllegalArgumentException("a biome parameter is missing");
        float min, max;
        if (e.isJsonPrimitive()) min = max = e.getAsFloat();
        else if (e.isJsonArray()) {
            min = e.getAsJsonArray().get(0).getAsFloat();
            max = e.getAsJsonArray().get(1).getAsFloat();
        } else {
            min = e.getAsJsonObject().get("min").getAsFloat();
            max = e.getAsJsonObject().get("max").getAsFloat();
        }
        if (min > max) throw new IllegalArgumentException("a biome parameter has min " + min + " above max " + max);
        JsonArray a = new JsonArray(2);
        a.add(BiomeSampler.quantize(min));
        a.add(BiomeSampler.quantize(max));
        return a;
    }

    /** 바이옴 HolderSet: "#태그", 이름 하나, 이름 목록. */
    static LinkedHashSet<String> biomeSet(JsonElement e) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (e == null) throw new IllegalArgumentException("No key biomes");
        if (e.isJsonArray()) for (JsonElement x : e.getAsJsonArray()) out.add(id(x));
        else if (e.getAsString().startsWith("#")) out.addAll(org.domi.furnace.server.world.gen.structure.StructureRegistry.biomeTag(ResourceId.parse(e.getAsString().substring(1)).toString()));
        else out.add(id(e));
        return out;
    }

    private static String known(String biome, RegistrySet registries) {
        String full = ResourceId.parse(biome).toString();
        if (registries.indexOf(BIOME, full) < 0) throw new IllegalArgumentException("unknown biome " + full);
        return full;
    }

    private static String id(JsonElement e) { return ResourceId.parse(e.getAsString()).toString(); }

    /** 파라미터 목록에 나온 바이옴(처음 나온 순서). */
    List<String> biomeOrder() {
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        for (JsonElement e : biomes.params()) seen.add(e.getAsJsonObject().get("biome").getAsString());
        return new ArrayList<>(seen);
    }

    /** 이 생성기의 계열 — 네더·엔드의 노이즈 설정을 그대로 쓰면 그 차원, 아니면 오버월드. 바닐라에는 없는 구분이라 지형에는 쓰이지 않는다. */
    public NoiseWorldSource.Dimension family() {
        for (var d : NoiseWorldSource.Dimension.values()) if (d.noiseSettingsId().equals(settingsId)) return d;
        return NoiseWorldSource.Dimension.OVERWORLD;
    }

    /** 팩의 차원 정의(dimension/*.json) → level.dat 에 적는 compound. 정수는 Int(바이트는 참·거짓 자리), 소수는 Double. */
    public static NbtCompound stemNbt(JsonElement stem) {
        if (nbt(stem) instanceof NbtCompound c) return c;
        throw new IllegalArgumentException("not a JSON object");
    }

    private static Object nbt(JsonElement e) {
        if (e instanceof JsonObject o) {
            NbtCompound c = new NbtCompound();
            for (var en : o.entrySet()) if (!en.getValue().isJsonNull()) c.put(en.getKey(), nbt(en.getValue()));
            return c;
        }
        if (e instanceof JsonArray a) {
            List<Object> items = new ArrayList<>(a.size());
            for (JsonElement x : a) items.add(nbt(x));
            boolean mixed = items.stream().anyMatch(Double.class::isInstance);   // [0, 0.5] 처럼 섞인 수는 모두 소수로(NBT 목록은 한 종류)
            NbtList l = new NbtList(items.isEmpty() ? NbtIo.TAG_END : mixed ? NbtIo.TAG_DOUBLE : tag(items.get(0)));
            for (Object x : items) {
                Object v = mixed && x instanceof Number n ? n.doubleValue() : x;
                if (tag(v) != (mixed ? NbtIo.TAG_DOUBLE : tag(items.get(0)))) throw new IllegalArgumentException("a list mixes value types");
                l.add(v);
            }
            return l;
        }
        JsonPrimitive p = e.getAsJsonPrimitive();
        if (p.isString()) return p.getAsString();
        if (p.isBoolean()) return (byte) (p.getAsBoolean() ? 1 : 0);
        double d = p.getAsDouble();
        if (d == Math.rint(d) && Math.abs(d) <= Integer.MAX_VALUE && !p.getAsString().contains(".")) return (int) d;
        return d;
    }

    private static byte tag(Object v) {
        if (v instanceof Byte) return NbtIo.TAG_BYTE;
        if (v instanceof Integer) return NbtIo.TAG_INT;
        if (v instanceof Double) return NbtIo.TAG_DOUBLE;
        if (v instanceof String) return NbtIo.TAG_STRING;
        return v instanceof NbtList ? NbtIo.TAG_LIST : NbtIo.TAG_COMPOUND;
    }

    /** NBT → JSON(바닐라 코덱이 level.dat 에 쓴 것을 그대로 읽는다). 바이트는 참·거짓이다(이 정의에 바이트 정수는 없다). */
    private static JsonElement json(Object v) {
        if (v instanceof NbtCompound c) {
            JsonObject o = new JsonObject();
            for (Map.Entry<String, Object> e : c.tags().entrySet()) o.add(e.getKey(), json(e.getValue()));
            return o;
        }
        if (v instanceof NbtList l) {
            JsonArray a = new JsonArray();
            for (Object x : l.items()) a.add(json(x));
            return a;
        }
        if (v instanceof int[] ints) {   // NbtOps 는 정수 목록을 배열 태그로 적는다
            JsonArray a = new JsonArray();
            for (int i : ints) a.add(i);
            return a;
        }
        if (v instanceof Byte b) return new JsonPrimitive(b != 0);
        if (v instanceof Number n) return new JsonPrimitive(n);
        if (v instanceof String s) return new JsonPrimitive(s);
        throw new IllegalArgumentException("unexpected NBT value " + (v == null ? "null" : v.getClass().getSimpleName()));
    }
}
