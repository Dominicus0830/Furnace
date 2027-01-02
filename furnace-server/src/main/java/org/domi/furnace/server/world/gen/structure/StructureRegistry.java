// worldgen/structure, structure_set JSON + 바이옴 태그 로더 — 바닐라 레지스트리 순서(파일 이름순)로 step별 구조물 그룹을 제공한다.
// 내장 바닐라 자료 위에 켜진 데이터 팩의 정의(WorldgenPacks)를 겹친다.
package org.domi.furnace.server.world.gen.structure;

import org.domi.furnace.api.GameVersion;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.world.gen.WorldgenPacks;

public final class StructureRegistry {

    /** vanilla GenerationStep.Decoration 순서. */
    public static final List<String> STEPS = List.of(
        "raw_generation", "lakes", "local_modifications", "underground_structures", "surface_structures",
        "strongholds", "underground_ores", "underground_decoration", "fluid_springs", "vegetal_decoration", "top_layer_modification");

    public record Def(String id, String type, int step, String terrainAdaptation, Set<String> biomes, JsonObject json) {}

    public record Entry(String structureId, int weight) {}

    public record ExclusionZone(String otherSet, int chunkCount) {}

    public record SetDef(String id, List<Entry> entries, RandomSpreadStructurePlacement spread, ConcentricRings rings, ExclusionZone exclusion) {}

    /** frequency·method 는 바닐라 링 배치에 없지만 코덱은 받는다(StructurePlacement.placementCodec) — 데이터 팩이 쓸 수 있다. */
    public record ConcentricRings(int distance, int spread, int count, Set<String> preferredBiomes, int salt, float frequency,
                                  FrequencyReductionMethod method) {
        /** StructurePlacement.applyAdditionalChunkRestrictions. */
        boolean allows(long seed, int cx, int cz) { return frequency >= 1.0F || method.shouldGenerate(seed, salt, cx, cz, frequency); }
    }

    // 넣은 순서 = 바닐라 레지스트리 순서(WorldgenPacks.FILE_ORDER)
    private final Map<String, Def> structures = new LinkedHashMap<>();
    private final Map<String, SetDef> sets = new LinkedHashMap<>();
    /** 솔트를 바꾼 세트의 원래 것({@link #original}). */
    private final Map<String, SetDef> originals = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, int[]> locateOffsets = new java.util.HashMap<>();
    private final List<List<Def>> byStep;

    /** 지금 켜진 데이터 팩까지 읽는다. */
    public StructureRegistry() { this(WorldgenPacks.current()); }

    public StructureRegistry(WorldgenPacks packs) {
        Map<ResourceId, Def> defs = new TreeMap<>(WorldgenPacks.FILE_ORDER);
        for (String name : STRUCTURE_NAMES) {
            ResourceId id = new ResourceId("minecraft", name);
            if (packs.hidesBuiltin(WorldgenPacks.Kind.STRUCTURE, id)) continue;
            defs.put(id, parseStructure(id.toString(), readJson("worldgen/structure/" + name + ".json"), packs));
        }
        for (WorldgenPacks.Item it : packs.items(WorldgenPacks.Kind.STRUCTURE).values()) {
            try {
                Def d = parseStructure(it.id().toString(), it.json().getAsJsonObject(), packs);
                StructureTypes.create(d);   // 값이 잘못된 정의는 여기서 거른다 — 생성 스레드에서 예외가 나지 않게
                defs.put(it.id(), d);
            } catch (RuntimeException e) {
                packs.reject(it, WorldgenPacks.Kind.STRUCTURE, e.toString());
            }
        }
        defs.forEach((id, d) -> structures.put(id.toString(), d));

        Map<ResourceId, SetDef> setDefs = new TreeMap<>(WorldgenPacks.FILE_ORDER);
        for (String name : SET_NAMES) {
            ResourceId id = new ResourceId("minecraft", name);
            if (packs.hidesBuiltin(WorldgenPacks.Kind.STRUCTURE_SET, id)) continue;
            setDefs.put(id, parseSet(id.toString(), readJson("worldgen/structure_set/" + name + ".json"), packs));
        }
        for (WorldgenPacks.Item it : packs.items(WorldgenPacks.Kind.STRUCTURE_SET).values()) {
            try {
                setDefs.put(it.id(), parseSet(it.id().toString(), it.json().getAsJsonObject(), packs));
            } catch (RuntimeException e) {
                packs.reject(it, WorldgenPacks.Kind.STRUCTURE_SET, e.toString());
            }
        }
        setDefs.forEach((id, d) -> sets.put(id.toString(), d));
        if (packs.active()) for (SetDef d : List.copyOf(sets.values())) sets.put(d.id(), linked(d, packs));

        List<List<Def>> steps = new ArrayList<>();
        for (int i = 0; i < STEPS.size(); i++) steps.add(new ArrayList<>());
        for (Def d : structures.values()) steps.get(d.step()).add(d);
        byStep = List.copyOf(steps);
    }

    private static Def parseStructure(String id, JsonObject j, WorldgenPacks packs) {
        int step = STEPS.indexOf(j.get("step").getAsString());
        if (step < 0) throw new IllegalArgumentException("unknown step " + j.get("step"));
        String ta = j.has("terrain_adaptation") ? j.get("terrain_adaptation").getAsString() : "none";
        if (!TERRAIN_ADAPTATIONS.contains(ta)) throw new IllegalArgumentException("unknown terrain_adaptation " + ta);
        return new Def(id, id(j.get("type").getAsString()), step, ta, resolveBiomes(j.get("biomes"), packs), j);
    }

    private SetDef parseSet(String id, JsonObject j, WorldgenPacks packs) {
        List<Entry> entries = new ArrayList<>();
        for (JsonElement e : j.getAsJsonArray("structures")) {
            JsonObject eo = e.getAsJsonObject();
            entries.add(new Entry(id(eo.get("structure").getAsString()), range(eo, "weight", 1, Integer.MAX_VALUE, null)));
        }
        JsonObject pj = j.getAsJsonObject("placement");
        String ptype = id(pj.get("type").getAsString());
        int salt = range(pj, "salt", 0, Integer.MAX_VALUE, null);
        float frequency = pj.has("frequency") ? pj.get("frequency").getAsFloat() : 1.0F;
        if (!(frequency >= 0.0F && frequency <= 1.0F)) throw new IllegalArgumentException("frequency must be 0 to 1: " + frequency);
        FrequencyReductionMethod method = FrequencyReductionMethod.fromSerializedName(
            pj.has("frequency_reduction_method") ? pj.get("frequency_reduction_method").getAsString() : "default");
        RandomSpreadStructurePlacement spread = null;
        ConcentricRings rings = null;
        if (ptype.equals("minecraft:random_spread")) {
            spread = new RandomSpreadStructurePlacement(range(pj, "spacing", 0, 4096, null), range(pj, "separation", 0, 4096, null),
                pj.has("spread_type") && pj.get("spread_type").getAsString().equals("triangular") ? RandomSpreadType.TRIANGULAR : RandomSpreadType.LINEAR,
                salt, method, frequency);
        } else if (ptype.equals("minecraft:concentric_rings")) {
            rings = new ConcentricRings(range(pj, "distance", 0, 1023, null), range(pj, "spread", 0, 1023, null), range(pj, "count", 1, 4095, null),
                resolveBiomes(pj.get("preferred_biomes"), packs), salt, frequency, method);
        } else {
            throw new IllegalArgumentException("unsupported placement: " + ptype);
        }
        ExclusionZone ez = null;
        if (pj.has("exclusion_zone")) {
            JsonObject zj = pj.getAsJsonObject("exclusion_zone");
            ez = new ExclusionZone(id(zj.get("other_set").getAsString()), range(zj, "chunk_count", 1, 16, null));
        }
        int[] offset = null;
        if (pj.has("locate_offset")) {
            JsonArray lo = pj.getAsJsonArray("locate_offset");
            offset = new int[]{lo.get(0).getAsInt(), lo.get(1).getAsInt(), lo.get(2).getAsInt()};
        }
        if (offset != null) locateOffsets.put(id, offset);
        else locateOffsets.remove(id);
        return new SetDef(id, List.copyOf(entries), spread, rings, ez);
    }

    /**
     * 팩이 가리키는 것이 없거나 배제 구역이 돌고 돌면(바닐라는 월드를 열지 못하거나 생성 중 멈춘다) 그 연결만 끊는다. 항목이 하나도 없는 세트는 그대로 둔다 —
     * 바닐라 구조물을 끄는 흔한 방법이고, 다른 세트의 배제 구역은 빈 세트의 자리도 본다.
     */
    private SetDef linked(SetDef d, WorldgenPacks packs) {
        List<Entry> entries = new ArrayList<>();
        for (Entry e : d.entries()) {
            if (structures.containsKey(e.structureId())) entries.add(e);
            else packs.warnOnce("set-entry " + d.id() + " " + e.structureId(), () -> Lang.t("worldgen-packs.set-entry-missing", d.id(), e.structureId()));
        }
        ExclusionZone ez = d.exclusion();
        if (ez != null) {
            Set<String> seen = new HashSet<>(Set.of(d.id()));
            for (ExclusionZone z = ez; z != null; ) {
                SetDef other = sets.get(z.otherSet());
                if (other == null || !seen.add(other.id())) {
                    packs.warnOnce("set-exclusion " + d.id(), () -> Lang.t("worldgen-packs.set-exclusion-invalid", d.id(), d.exclusion().otherSet()));
                    ez = null;
                    break;
                }
                z = other.exclusion();
            }
        }
        return new SetDef(d.id(), List.copyOf(entries), d.spread(), d.rings(), ez);
    }

    private static final Set<String> TERRAIN_ADAPTATIONS = Set.of("none", "bury", "beard_thin", "beard_box", "encapsulate");

    /** ResourceLocation 꼴(이름공간이 없으면 minecraft). */
    public static String id(String s) { return ResourceId.parse(s).toString(); }

    /** 바닐라 Codec.intRange — fallback 이 null 이면 꼭 있어야 한다. */
    static int range(JsonObject o, String key, int min, int max, Integer fallback) {
        if (!o.has(key)) {
            if (fallback == null) throw new IllegalArgumentException("no key " + key);
            return fallback;
        }
        int v = o.get(key).getAsInt();
        if (v < min || v > max) throw new IllegalArgumentException(key + " must be " + min + " to " + max + ": " + v);
        return v;
    }

    /** 구조물 id 전부(레지스트리 순서). */
    public java.util.Collection<String> ids() { return structures.keySet(); }

    public Def structure(String id) { return structures.get(id); }

    public Map<String, SetDef> sets() { return sets; }

    /** 그 무작위 분산 세트의 솔트를 바꾼다(Spigot seed-*). 청크를 만들기 전, 월드를 여는 때에만 부른다. */
    void salt(String setId, int salt) {
        SetDef d = sets.get(setId);
        if (d == null || d.spread() == null) return;
        var p = d.spread();
        var method = switch (p.frequencyReductionMethod()) {
            case LEGACY_TYPE_2 -> FrequencyReductionMethod.SALTED_LEGACY_TYPE_2;
            case LEGACY_TYPE_3 -> FrequencyReductionMethod.SALTED_LEGACY_TYPE_3;
            default -> p.frequencyReductionMethod();
        };
        originals.putIfAbsent(setId, d);
        sets.put(setId, new SetDef(d.id(), d.entries(),
                new RandomSpreadStructurePlacement(p.spacing(), p.separation(), p.spreadType(), salt, method, p.frequency()), d.rings(), d.exclusion()));
    }

    /** 솔트를 바꾸기 전의 세트. Paper 처럼 다른 세트의 배제 구역(exclusion_zone)은 원래 것을 본다. */
    SetDef original(String setId) {
        SetDef d = originals.get(setId);
        return d != null ? d : sets.get(setId);
    }

    /** StructurePlacement.locateOffset(기본 0,0,0). */
    public int[] locateOffset(String setId) { return locateOffsets.getOrDefault(setId, new int[3]); }

    /** 바닐라 1.21.1 worldgen/structure 태그 이름(data/minecraft/tags/worldgen/structure). */
    private static final List<String> STRUCTURE_TAG_NAMES = List.of(
        "cats_spawn_as_black", "cats_spawn_in", "dolphin_located", "eye_of_ender_located", "mineshaft", "ocean_ruin",
        "on_desert_village_maps", "on_jungle_explorer_maps", "on_ocean_explorer_maps", "on_plains_village_maps", "on_savanna_village_maps",
        "on_snowy_village_maps", "on_swamp_explorer_maps", "on_taiga_village_maps", "on_treasure_maps", "on_trial_chambers_maps",
        "on_woodland_explorer_maps", "ruined_portal",
        "shipwreck", "village");

    /** 구조물 태그 id 전부(데이터 팩 것 포함) — 명령 제안용. */
    public static List<String> structureTagNames() {
        WorldgenPacks packs = WorldgenPacks.current();
        if (packs.overridesStructureTags()) return List.copyOf(packs.structureTagNames());
        return STRUCTURE_TAG_NAMES.stream().map(t -> "minecraft:" + t).toList();
    }

    /** 구조물 태그(worldgen/structure 태그)의 구조물 id 목록(파일 순서, 중첩 태그 펼침, 데이터 팩 것 포함). 없는 태그면 null. */
    public static List<String> structureTag(String tag) {
        WorldgenPacks packs = WorldgenPacks.current();
        return packs.overridesStructureTags() ? packs.structureTag(tag.contains(":") ? tag : "minecraft:" + tag) : builtinStructureTag(tag);
    }

    private static List<String> builtinStructureTag(String tag) {
        String ns = tag.contains(":") ? tag.substring(0, tag.indexOf(':')) : "minecraft";
        String path = tag.contains(":") ? tag.substring(tag.indexOf(':') + 1) : tag;
        if (!ns.equals("minecraft")) return null;
        String res = "worldgen/" + GameVersion.RESOURCE_TAG + "/tags/worldgen/structure/" + path + ".json";
        if (org.domi.furnace.server.data.BuiltinResources.url(res) == null) return null;
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        for (JsonElement v : readResource(res).getAsJsonArray("values")) {
            String s = v.isJsonObject() ? v.getAsJsonObject().get("id").getAsString() : v.getAsString();
            if (s.startsWith("#")) {
                List<String> inner = builtinStructureTag(s.substring(1));
                if (inner != null) out.addAll(inner);
            } else {
                out.add(s.contains(":") ? s : "minecraft:" + s);
            }
        }
        return List.copyOf(out);
    }

    /** step ordinal별 구조물 목록(레지스트리 순서). */
    public List<Def> structuresOfStep(int step) { return byStep.get(step); }

    // ------------------------------------------------------------------ 바이옴 태그 해석

    static Set<String> resolveBiomes(JsonElement e) { return resolveBiomes(e, WorldgenPacks.current()); }

    static Set<String> resolveBiomes(JsonElement e, WorldgenPacks packs) {
        List<String> refs = new ArrayList<>(), tags = new ArrayList<>();
        if (e.isJsonArray()) {
            for (JsonElement x : e.getAsJsonArray()) addTopRef(refs, tags, x.getAsString());
        } else {
            addTopRef(refs, tags, e.getAsString());
        }
        Set<String> out = new HashSet<>();
        for (String ref : refs) addBiomeRef(out, ref);
        // 태그로 고른 집합은 데이터 팩 태그와 시작 뒤 플러그인이 바꾼 태그 구성원(LateBiomeTags)도 본다
        return org.domi.furnace.server.world.gen.LateBiomeTags.view(packs.biomes(refs, Set.copyOf(out)), tags);
    }

    private static void addTopRef(List<String> refs, List<String> tags, String ref) {
        if (ref.startsWith("#")) {
            String tag = id(ref.substring(1));
            tags.add(tag);
            refs.add("#" + tag);
        } else {
            refs.add(id(ref));
        }
    }

    /** 바이옴 태그(예: minecraft:water_on_map_outlines)가 담은 바이옴 이름들(중첩 태그 풀이, 데이터 팩 태그 포함). */
    public static Set<String> biomeTag(String tagId) { return resolveBiomes(new com.google.gson.JsonPrimitive("#" + tagId)); }

    private static void addBiomeRef(Set<String> out, String ref) {
        if (!ref.startsWith("#")) { out.add(ref); return; }
        String tag = ref.substring(1);
        if (!tag.startsWith("minecraft:")) return;   // 내장 자료에 없는 태그(데이터 팩 태그) — 바닐라도 묶이지 않은 태그는 빈 집합이다
        String path = "worldgen/" + GameVersion.RESOURCE_TAG + "/tags/worldgen/biome/" + tag.substring("minecraft:".length()) + ".json";
        if (org.domi.furnace.server.data.BuiltinResources.url(path) == null) return;
        JsonObject j = readResource(path);
        for (JsonElement v : j.getAsJsonArray("values")) {
            String s = v.isJsonObject() ? v.getAsJsonObject().get("id").getAsString() : v.getAsString();
            addBiomeRef(out, s);
        }
    }

    /** 구조물 정의 JSON 원본(id → JSON, 레지스트리 순서, 데이터 팩 것 포함) — 런타임 질의용, 엔진 없이 읽는다. */
    public static Map<String, JsonObject> structureJsons() { return WorldgenPacks.current().structures().jsons(); }

    private volatile Map<String, JsonObject> jsons;

    private Map<String, JsonObject> jsons() {
        Map<String, JsonObject> m = jsons;
        if (m == null) {
            m = new LinkedHashMap<>();
            for (Def d : structures.values()) m.put(d.id(), d.json());
            jsons = m = java.util.Collections.unmodifiableMap(m);
        }
        return m;
    }

    /** Structure.terrainAdaptation — 모르는 구조물은 "none". */
    public static String terrainAdaptationOf(String id) {
        Def d = WorldgenPacks.current().structures().structure(id);
        return d != null ? d.terrainAdaptation() : "none";
    }

    private static JsonObject readJson(String rel) { return readResource("worldgen/" + GameVersion.RESOURCE_TAG + "/" + rel); }

    private static JsonObject readResource(String path) {
        try (InputStream in = org.domi.furnace.server.data.BuiltinResources.stream(path)) {
            if (in == null) throw new IllegalArgumentException("resource is missing: " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static final List<String> STRUCTURE_NAMES = List.of(
        "ancient_city", "bastion_remnant", "buried_treasure", "desert_pyramid", "end_city", "fortress", "igloo", "jungle_pyramid",
        "mansion", "mineshaft", "mineshaft_mesa", "monument", "nether_fossil", "ocean_ruin_cold", "ocean_ruin_warm", "pillager_outpost",
        "ruined_portal", "ruined_portal_desert", "ruined_portal_jungle", "ruined_portal_mountain", "ruined_portal_nether",
        "ruined_portal_ocean", "ruined_portal_swamp", "shipwreck", "shipwreck_beached", "stronghold", "swamp_hut", "trail_ruins",
        "trial_chambers", "village_desert", "village_plains", "village_savanna", "village_snowy", "village_taiga");

    /** 있는 구조물 세트 id 인가(이름공간 없으면 minecraft, 데이터 팩 것 포함). */
    public static boolean isKnownSet(String id) {
        ResourceId r = ResourceId.tryParse(id);
        return r != null && WorldgenPacks.current().structures().sets().containsKey(r.toString());
    }

    private static final List<String> SET_NAMES = List.of(
        "ancient_cities", "buried_treasures", "desert_pyramids", "end_cities", "igloos", "jungle_temples", "mineshafts",
        "nether_complexes", "nether_fossils", "ocean_monuments", "ocean_ruins", "pillager_outposts", "ruined_portals", "shipwrecks",
        "strongholds", "swamp_huts", "trail_ruins", "trial_chambers", "villages", "woodland_mansions");
}
