// 차원의 carver 목록 — 바닐라 차원은 모든 바이옴이 같은 목록이라 하나만 둔다(오버월드 cave 0.15 + cave_extra_underground 0.07 + canyon 0.01).
// 데이터 팩이 바이옴·카버를 바꾸면 바이옴마다의 목록(BiomeGenerationSettings.getCarvers(AIR))으로 읽는다.
package org.domi.furnace.server.world.gen.carver;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.world.gen.WorldgenData;
import org.domi.furnace.server.world.gen.feature.BlockTags;

@org.domi.furnace.server.VanillaPort("net.minecraft.data.worldgen.Carvers")
public final class OverworldCarvers {

    public record Entry(WorldCarver carver, CarverConfig config) {}

    private final List<Entry> entries;
    /** 바이옴 레지스트리 id → 목록(바이옴마다 다를 때만, 아니면 null). */
    private final List<List<Entry>> byBiome;
    private final boolean fromPacks;

    private OverworldCarvers(List<Entry> entries) { this(entries, null, false); }

    private OverworldCarvers(List<Entry> entries, List<List<Entry>> byBiome, boolean fromPacks) {
        this.entries = entries;
        this.byBiome = byBiome;
        this.fromPacks = fromPacks;
    }

    /** 모든 바이옴이 같은 목록일 때 그 목록. */
    public List<Entry> entries() { return entries; }

    /** 바이옴마다 목록이 다른가 — 그러면 시작 청크의 바이옴으로 {@link #entries(int)} 를 묻는다. */
    public boolean perBiome() { return byBiome != null; }

    /** 그 바이옴의 목록. */
    public List<Entry> entries(int biomeId) {
        return byBiome == null ? entries : biomeId >= 0 && biomeId < byBiome.size() ? byBiome.get(biomeId) : List.of();
    }

    /** 카버가 쓸 난수. */
    public WorldgenRandom random() { return fromPacks ? WorldgenRandom.keepingGaussian() : new WorldgenRandom(); }

    public static OverworldCarvers load() {
        Gson gson = new Gson();
        JsonObject cave      = loadJson(gson, "worldgen/" + GameVersion.RESOURCE_TAG + "/configured_carver/cave.json");
        JsonObject caveExtra = loadJson(gson, "worldgen/" + GameVersion.RESOURCE_TAG + "/configured_carver/cave_extra_underground.json");
        JsonObject canyon    = loadJson(gson, "worldgen/" + GameVersion.RESOURCE_TAG + "/configured_carver/canyon.json");
        return new OverworldCarvers(List.of(
            new Entry(new CaveWorldCarver(),   CarverConfig.Cave.fromJson(cave.get("config").getAsJsonObject())),
            new Entry(new CaveWorldCarver(),   CarverConfig.Cave.fromJson(caveExtra.get("config").getAsJsonObject())),
            new Entry(new CanyonWorldCarver(), CarverConfig.Canyon.fromJson(canyon.get("config").getAsJsonObject()))
        ));
    }

    /** carver 없는 차원(엔드). */
    public static OverworldCarvers none() { return new OverworldCarvers(List.of()); }

    /** 네더 바이옴 공통 carver: nether_cave 하나(교체 가능 블록 = 설정의 replaceable 태그). */
    public static OverworldCarvers loadNether() {
        JsonObject carver = loadJson(new Gson(), "worldgen/" + GameVersion.RESOURCE_TAG + "/configured_carver/nether_cave.json");
        return new OverworldCarvers(List.of(entry(carver)));
    }

    /**
     * 가능한 바이옴들의 정의(데이터 팩 먼저)에 적힌 carvers.air 로 읽는다. registryBiomes 는 레지스트리 순서의 바이옴 이름이고
     * 목록은 그 번호로 묻는다. 못 읽는 카버는 알리고 그것만 뺀다.
     */
    public static OverworldCarvers forBiomes(WorldgenData data, List<String> possible, List<String> registryBiomes) {
        Map<String, Entry> named = new HashMap<>();
        Map<String, List<Entry>> lists = new HashMap<>();
        for (String biome : possible) {
            JsonElement air = data.hasBiome(biome) && data.biome(biome).get("carvers") instanceof JsonObject c ? c.get("air") : null;
            lists.put(biome, air == null ? List.of() : list(data, biome, air, named));
        }
        if (lists.values().stream().distinct().count() <= 1) {
            return new OverworldCarvers(lists.isEmpty() ? List.of() : lists.values().iterator().next(), null, true);
        }
        List<List<Entry>> byBiome = new ArrayList<>(registryBiomes.size());
        for (String b : registryBiomes) byBiome.add(lists.getOrDefault(b, List.of()));
        return new OverworldCarvers(List.of(), byBiome, true);
    }

    /** 카버 HolderSet: 이름 하나, 이름·정의의 목록. */
    private static List<Entry> list(WorldgenData data, String biome, JsonElement e, Map<String, Entry> named) {
        JsonArray refs = new JsonArray();
        if (e.isJsonArray()) refs = e.getAsJsonArray();
        else refs.add(e);
        List<Entry> out = new ArrayList<>(refs.size());
        for (JsonElement ref : refs) {
            String id = ref.isJsonObject() ? "(inline)" : ref.getAsString();
            try {
                if (ref.isJsonObject()) out.add(entry(ref.getAsJsonObject()));
                else {
                    String full = ResourceId.parse(id).toString();
                    Entry known = named.get(full);
                    if (known == null) named.put(full, known = entry(data.configuredCarver(full)));
                    out.add(known);
                }
            } catch (RuntimeException ex) {
                data.packs().warnOnce("carver " + id + (ref.isJsonObject() ? biome : ""),
                        () -> org.domi.furnace.server.i18n.Lang.t("worldgen-packs.carver-failed", id, biome, String.valueOf(ex.getMessage())));
            }
        }
        return out;
    }

    /** 바닐라 ConfiguredWorldCarver 하나. */
    private static Entry entry(JsonObject carver) {
        String type = ResourceId.parse(carver.get("type").getAsString()).toString();
        JsonObject cfg = carver.getAsJsonObject("config");
        Set<String> replaceable = blocks(cfg.get("replaceable"));
        return switch (type) {
            case "minecraft:cave" -> new Entry(new CaveWorldCarver(replaceable), CarverConfig.Cave.fromJson(cfg));
            case "minecraft:nether_cave" -> new Entry(CaveWorldCarver.nether(replaceable), CarverConfig.Cave.fromJson(cfg));
            case "minecraft:canyon" -> new Entry(new CanyonWorldCarver(replaceable), CarverConfig.Canyon.fromJson(cfg));
            default -> throw new IllegalArgumentException("unknown carver type " + type);
        };
    }

    /** 블록 HolderSet: "#태그", 이름 하나, 이름 목록. */
    private static Set<String> blocks(JsonElement e) {
        if (e == null) throw new IllegalArgumentException("No key replaceable");
        if (e.isJsonArray()) {
            Set<String> out = new java.util.HashSet<>();
            for (JsonElement x : e.getAsJsonArray()) out.add(ResourceId.parse(x.getAsString()).toString());
            return Set.copyOf(out);
        }
        String s = e.getAsString();
        return s.startsWith("#") ? Set.copyOf(BlockTags.get().blocksOf(ResourceId.parse(s.substring(1)).toString())) : Set.of(ResourceId.parse(s).toString());
    }

    private static JsonObject loadJson(Gson gson, String path) {
        try (var in = OverworldCarvers.class.getClassLoader().getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Resource not found: " + path);
            return gson.fromJson(new InputStreamReader(in), JsonObject.class);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
