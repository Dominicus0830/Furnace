// 데이터 팩의 월드젠 자료(구조물·지형지물·바이옴·노이즈 설정·밀도 함수·카버·기본 차원 생성기 정의와 바이옴·구조물 태그) — 서버 내장 바닐라 자료 위에 겹친다.
//  - 정의(JSON)는 바닐라 worldgen 레지스트리처럼 서버 시작 때 한 번만 읽어 고정한다(/reload 로 안 바뀐다). 태그는 /reload 때 다시 읽는다.
//  - 바닐라 팩에서 온 것은 담지 않는다: 그 몫은 지금까지처럼 내장 자료(classpath worldgen/<판>)로 읽는다. 겹칠 팩이 없으면 결과가 전과 같다.
//  - 잘못된 항목은 DynamicRegistries 와 같이 오류를 남기고 그 항목만 뺀다(바닐라는 월드를 열지 않는다).
//  - 구조물 모양(.nbt)은 여기가 아니라 TemplateManager 가 읽는다(바닐라도 레지스트리가 아니라 /reload 로 바뀌는 리소스다).
package org.domi.furnace.server.world.gen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.AbstractSet;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.data.PackRepository;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.data.ResourceManager;
import org.domi.furnace.server.data.TagLoader;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.gen.structure.StructureRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class WorldgenPacks {

    private static final Logger log = LoggerFactory.getLogger("Furnace");
    private static final String EXT = ".json";
    private static final String BIOME = "minecraft:worldgen/biome", STRUCTURE = "minecraft:worldgen/structure";

    public enum Kind {
        STRUCTURE("structure"), STRUCTURE_SET("structure_set"), TEMPLATE_POOL("template_pool"), PROCESSOR_LIST("processor_list"),
        PLACED_FEATURE("placed_feature"), CONFIGURED_FEATURE("configured_feature"),
        BIOME("biome"), NOISE_SETTINGS("noise_settings"), DENSITY_FUNCTION("density_function"), NOISE("noise"), CONFIGURED_CARVER("configured_carver"),
        PARAMETER_LIST("multi_noise_biome_source_parameter_list"), DIMENSION("dimension", true), DIMENSION_TYPE("dimension_type", true);

        public final String dir;

        Kind(String name) { this("worldgen/" + name, true); }

        Kind(String dir, boolean root) { this.dir = dir; }
    }

    /** 팩에서 온 정의 하나. */
    public record Item(ResourceId id, String pack, JsonElement json) {}

    /**
     * 바닐라 레지스트리 번호 순서: RegistryDataLoader 는 파일 위치(경로에 ".json" 이 붙은 채) 순으로 등록한다. 구조물 순서는 장식 난수(setFeatureSeed 의
     * 번호)와 세트 훑기 순서가 되므로 확장자까지 견준다("a-b.json" 이 "a.json" 보다 앞).
     */
    public static final Comparator<ResourceId> FILE_ORDER =
            Comparator.comparing((ResourceId id) -> id.path() + EXT).thenComparing(ResourceId::namespace);

    /** 태그 한 벌. 팩이 태그를 건드리지 않으면 이것 자체가 없다(내장 자료로 푼다). */
    private record Tags(Map<String, List<String>> biomes, Map<String, List<String>> structures) {}

    /** 팩이 없는 내장 자료만(시험·도구, 데이터 팩을 읽기 전). */
    public static final WorldgenPacks BUILTIN = new WorldgenPacks(Map.of(), Map.of(), null);

    private static volatile WorldgenPacks current = BUILTIN;

    /** 지금 켜진 것. 생성기는 만들어질 때 이것을 잡아 끝까지 쓴다. */
    public static WorldgenPacks current() { return current; }

    private final Map<Kind, Map<ResourceId, Item>> items;
    /** 내장 자료에 없는 바닐라 노이즈 설정(caves · floating_islands — 바닐라 차원은 안 쓰고 팩의 차원만 쓴다). 서버가 받아 둔 바닐라 자료에서 온다. */
    private final Map<ResourceId, JsonElement> vanillaNoiseSettings;
    private final Predicate<ResourceId> filtered;   // 바닐라 것을 숨기는 팩 filter(없으면 null)
    private final Set<String> reported = ConcurrentHashMap.newKeySet();
    private volatile Tags tags;
    private volatile StructureRegistry view;

    private WorldgenPacks(Map<Kind, Map<ResourceId, Item>> items, Map<ResourceId, JsonElement> vanillaNoiseSettings, Predicate<ResourceId> filtered) {
        this.items = items;
        this.vanillaNoiseSettings = vanillaNoiseSettings;
        this.filtered = filtered;
    }

    // ------------------------------------------------------------------ 설치

    /** 서버 시작: rm 의 팩들을 읽어 지금 것으로 건다(생성기를 만들기 전에). */
    public static WorldgenPacks install(ResourceManager rm) {
        return install(read(rm), rm);
    }

    /** {@link #read} 로 읽어 둔 것을 건다 — 팩 바이옴을 넣은 레지스트리(RegistrySet.current)가 이미 걸려 있어야 태그가 그 바이옴을 안다. */
    public static WorldgenPacks install(WorldgenPacks p, ResourceManager rm) {
        p.reloadTags(rm);
        current = p;
        PackBiomes.install(p);
        return p;
    }

    /** 이것이 지금 것이면 내린다(서버 종료·시험 정리). */
    public static void uninstall(WorldgenPacks p) {
        if (p == null || current != p) return;
        current = BUILTIN;
        PackBiomes.install(BUILTIN);
    }

    public static WorldgenPacks read(ResourceManager rm) {
        Map<Kind, Map<ResourceId, Item>> items = new EnumMap<>(Kind.class);
        Map<ResourceId, JsonElement> vanillaNoiseSettings = new HashMap<>();
        for (Kind k : Kind.values()) {
            Map<ResourceId, Item> m = new TreeMap<>(FILE_ORDER);
            for (var e : rm.listResources(k.dir, id -> id.path().endsWith(EXT)).entrySet()) {
                String pack = e.getValue().packId();
                boolean vanilla = PackRepository.VANILLA.equals(pack);
                ResourceId file = e.getKey(), id = elementId(k.dir, file);
                if (vanilla && (k != Kind.NOISE_SETTINGS || WorldgenData.bundledNoiseSettings(id))) continue;
                try (InputStream in = e.getValue().open().get()) {
                    JsonElement json = normalize(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)));
                    if (vanilla) vanillaNoiseSettings.put(id, json);
                    else m.put(id, new Item(id, pack, json));
                } catch (Exception ex) {
                    log.error("Failed to parse {} from pack {}", file, pack, ex);
                }
            }
            if (k == Kind.BIOME || k == Kind.DIMENSION_TYPE) {
                m.values().removeIf(it -> {
                    String why = k == Kind.BIOME ? PackBiomes.problem(it.json()) : org.domi.furnace.server.world.PackDimensionTypes.problem(it.json());
                    if (why != null) log.error(Lang.t("worldgen-packs.rejected", k.dir, it.id(), it.pack(), why));
                    return why != null;
                });
            }
            if (!m.isEmpty()) items.put(k, Collections.unmodifiableMap(m));
        }
        return new WorldgenPacks(items, Map.copyOf(vanillaNoiseSettings), rm.filtersAbove(PackRepository.VANILLA));
    }

    private static ResourceId elementId(String dir, ResourceId file) {
        return file.withPath(file.path().substring(dir.length() + 1, file.path().length() - EXT.length()));
    }

    /**
     * 바이옴·구조물 태그를 rm 에서 다시 읽는다(시작·/reload). 바닐라 팩 몫은 내장 자료로 대신하고 그 위에 다른 팩들을 바닐라 규칙(replace·required)으로 쌓는다.
     * 돌려준 것을 실행하면 바꾸기 전 태그로 되돌린다(다시 읽기가 실패했을 때).
     */
    public Runnable reloadTags(ResourceManager rm) {
        Tags before = tags;
        Set<String> biomes = new HashSet<>(RegistrySet.current().entries(BIOME));
        for (ResourceId id : items(Kind.BIOME).keySet()) biomes.add(id.toString());
        Map<String, List<String>> b = TagLoader.loadOverBuiltin(rm, BIOME, tagBase(BIOME), biomes);
        Map<String, List<String>> s = TagLoader.loadOverBuiltin(rm, STRUCTURE, tagBase(STRUCTURE), structures().ids());
        tags = b == null && s == null ? null : new Tags(b, s);
        return () -> tags = before;
    }

    private static String tagBase(String registry) { return "worldgen/" + GameVersion.RESOURCE_TAG + "/" + TagLoader.tagsDir(registry); }

    // ------------------------------------------------------------------ 정의

    /** 팩이 정의를 하나라도 넣었거나 바닐라 것을 숨기는가. */
    public boolean active() { return !items.isEmpty() || filtered != null; }

    /** 그 종류의 팩 항목(레지스트리 순서). */
    public Map<ResourceId, Item> items(Kind kind) { return items.getOrDefault(kind, Map.of()); }

    /** 팩 항목 하나(없으면 null — 내장 자료를 본다). */
    public Item item(Kind kind, ResourceId id) { return items(kind).get(id); }

    /** 내장 자료에 없는 바닐라 노이즈 설정(없으면 null). */
    JsonElement vanillaNoiseSettings(ResourceId id) { return vanillaNoiseSettings.get(id); }

    /** 팩이 이 종류들 가운데 하나라도 넣거나(덮거나) 바닐라 것을 숨기는가. */
    public boolean touches(Kind... kinds) {
        for (Kind k : kinds) if (items.containsKey(k)) return true;
        return filtered != null;
    }

    /** 팩의 filter 가 이 바닐라 항목을 숨기는가. */
    public boolean hidesBuiltin(Kind kind, ResourceId id) {
        return filtered != null && filtered.test(id.withPath(kind.dir + "/" + id.path() + EXT));
    }

    /** 쓸 수 없는 팩 항목을 한 번만 알린다(같은 항목을 차원마다 다시 읽는다). */
    public void reject(Item item, Kind kind, String reason) {
        if (reported.add(kind + " " + item.id())) log.error(Lang.t("worldgen-packs.rejected", kind.dir, item.id(), item.pack(), reason));
    }

    /** 그 밖의 문제를 key 마다 한 번만 알린다. */
    public void warnOnce(String key, java.util.function.Supplier<String> message) {
        if (reported.add(key)) log.warn(message.get());
    }

    /** 이 팩들로 푼 구조물 목록(엔진 없이 묻는 명령·API·전리품 조건용). */
    public StructureRegistry structures() {
        StructureRegistry v = view;
        if (v == null) {
            synchronized (this) {
                v = view;
                if (v == null) view = v = new StructureRegistry(this);
            }
        }
        return v;
    }

    // ------------------------------------------------------------------ 태그

    /** 팩을 겹친 바이옴 태그의 구성원(없는 태그면 빈 목록). 팩이 바이옴 태그를 건드리지 않으면 null — 내장 태그를 쓴다. */
    public List<String> biomeTag(String tag) {
        Tags t = tags;
        return t == null || t.biomes == null ? null : t.biomes.getOrDefault(tag, List.of());
    }

    /** 팩을 겹친 구조물 태그의 구성원(없는 태그면 null). {@link #overridesStructureTags} 가 참일 때만 묻는다. */
    public List<String> structureTag(String tag) {
        Tags t = tags;
        return t == null || t.structures == null ? null : t.structures.get(tag);
    }

    /** 팩이 구조물 태그를 하나라도 건드리는가(거짓이면 내장 태그를 쓴다). */
    public boolean overridesStructureTags() {
        Tags t = tags;
        return t != null && t.structures != null;
    }

    /** 팩을 겹친 구조물 태그 이름들. */
    public Collection<String> structureTagNames() {
        Tags t = tags;
        return t == null || t.structures == null ? List.of() : t.structures.keySet();
    }

    /**
     * refs(바이옴 이름 또는 "#태그")가 고르는 바이옴. builtin 은 내장 태그로 푼 결과다. 팩 태그가 있으면 그것으로, /reload 로 바뀌면 바뀐 대로 답한다
     * (바닐라 HolderSet.Named 는 태그가 다시 묶이면 내용이 바뀐다).
     */
    public Set<String> biomes(List<String> refs, Set<String> builtin) {
        boolean anyTag = false;
        for (String r : refs) anyTag |= r.startsWith("#");
        return this == BUILTIN || !anyTag ? builtin : new LiveBiomes(List.copyOf(refs), builtin);
    }

    private final class LiveBiomes extends AbstractSet<String> {
        private final List<String> refs;
        private final Set<String> builtin;
        private volatile Resolved resolved;

        private record Resolved(Tags from, Set<String> set) {}

        LiveBiomes(List<String> refs, Set<String> builtin) {
            this.refs = refs;
            this.builtin = builtin;
        }

        private Set<String> now() {
            Tags t = tags;
            if (t == null || t.biomes == null) return builtin;
            Resolved r = resolved;
            if (r == null || r.from != t) {
                Set<String> out = new HashSet<>();
                for (String ref : refs) {
                    if (ref.startsWith("#")) out.addAll(t.biomes.getOrDefault(ref.substring(1), List.of()));
                    else out.add(ref);
                }
                resolved = r = new Resolved(t, Set.copyOf(out));
            }
            return r.set;
        }

        @Override
        public boolean contains(Object o) { return now().contains(o); }

        @Override
        public Iterator<String> iterator() { return now().iterator(); }

        @Override
        public int size() { return now().size(); }
    }

    // ------------------------------------------------------------------ JSON

    /** 값이 리소스 위치인 이름표 — 팩은 "minecraft:" 를 뺄 수 있다. */
    private static final Set<String> TYPE_KEYS = Set.of("type", "element_type", "processor_type", "predicate_type", "Name");
    /** 안쪽이 블록 상태 속성이라 건드리면 안 되는 자리({@code "type": "bottom"} 등). */
    private static final Set<String> OPAQUE_KEYS = Set.of("Properties", "properties", "nbt");

    /** 형식 이름표에 빠진 "minecraft:" 를 채운다(내장 자료를 읽는 코드는 붙은 꼴만 안다). */
    static JsonElement normalize(JsonElement e) {
        if (e.isJsonArray()) {
            JsonArray out = new JsonArray();
            for (JsonElement x : e.getAsJsonArray()) out.add(normalize(x));
            return out;
        }
        if (!e.isJsonObject()) return e;
        JsonObject in = e.getAsJsonObject(), out = new JsonObject();
        boolean staticData = in.get("type") instanceof JsonPrimitive t && t.isString() && StructureRegistry.id(t.getAsString()).equals("minecraft:append_static");
        for (var en : in.entrySet()) {
            JsonElement v = en.getValue();
            if (OPAQUE_KEYS.contains(en.getKey()) || staticData && en.getKey().equals("data")) out.add(en.getKey(), v);
            else if (TYPE_KEYS.contains(en.getKey()) && v instanceof JsonPrimitive p && p.isString()) out.addProperty(en.getKey(), StructureRegistry.id(p.getAsString()));
            else out.add(en.getKey(), normalize(v));
        }
        return out;
    }

    /** 내장 폴더(classpath) 아래 태그 파일들. */
    public static Map<ResourceId, JsonObject> builtinJson(String dir) {
        Map<ResourceId, JsonObject> out = new HashMap<>();
        for (String path : WorldgenIndex.listIds(WorldgenPacks.class.getClassLoader(), dir)) {
            try (InputStream in = WorldgenPacks.class.getClassLoader().getResourceAsStream(dir + "/" + path + EXT)) {
                out.put(new ResourceId("minecraft", path), JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
            } catch (java.io.IOException ex) {
                throw new java.io.UncheckedIOException(ex);
            }
        }
        return out;
    }
}
