// 데이터 주도 동기화 레지스트리(바닐라 RegistryDataLoader 의 동기화 부분): 켜진 데이터 팩의 <레지스트리>/*.json 과
// 플러그인이 부트스트랩 훅으로 더한 항목을 서버 시작 때 한 번 읽어 순서·내용을 정한다. /reload 로는 바뀌지 않는다(바닐라와 같다).
//  - 순서: 파일 id 순(경로 → namespace, 바닐라 ResourceLocation 순서) = 클라가 받는 번호.
//  - 바닐라 팩 그대로인 항목은 데이터 없이(클라가 아는 minecraft:core), 데이터 팩·플러그인 항목은 네트워크 NBT 를 싣는다.
//  - 바이옴·차원 타입은 base 에 이미 붙어 온다(플러그인 W2 몫, 그대로 둔다). 피해 유형은 아직 내장 목록.
//  - 채팅 유형은 목록·전송 데이터만 팩에서 읽는다(Paper 내장 팩의 paper:raw 포함). 서버가 쓰는 장식은 ChatType 에 아는 것뿐이다.
// 차이: 바닐라는 항목 하나라도 읽지 못하면 월드를 열지 않는다. Furnace 는 그 항목만 빼고 오류를 남긴다.
package org.domi.furnace.server.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.resources.RegistryDataLoader")
public final class DynamicRegistries {

    private static final Logger log = LoggerFactory.getLogger("Furnace");

    /** 데이터 팩에서 읽는 동기화 레지스트리. */
    public static final List<String> DATA_DRIVEN = List.of(
            "minecraft:banner_pattern", "minecraft:cat_variant", "minecraft:chat_type", "minecraft:chicken_variant", "minecraft:cow_variant",
            "minecraft:dialog", "minecraft:enchantment", "minecraft:frog_variant", "minecraft:instrument", "minecraft:jukebox_song",
            "minecraft:painting_variant", "minecraft:pig_variant", "minecraft:test_environment", "minecraft:test_instance",
            "minecraft:trim_material", "minecraft:trim_pattern", "minecraft:wolf_sound_variant", "minecraft:wolf_variant");

    /** 플러그인이 부트스트랩 훅으로 더한 항목(데이터 팩 JSON 과 같은 꼴). 같은 id 의 데이터 팩 파일이 있으면 그쪽이 이긴다. */
    public record Contribution(String owner, String registry, String id, JsonObject json) {}

    private record Def(JsonObject json, boolean known, String source) {}

    private static volatile DynamicRegistries current;

    private final RegistrySet registries;
    private final Map<String, Map<String, JsonObject>> definitions;
    private final Map<String, Map<String, String>> sources;

    private DynamicRegistries(RegistrySet registries, Map<String, Map<String, JsonObject>> definitions, Map<String, Map<String, String>> sources) {
        this.registries = registries;
        this.definitions = definitions;
        this.sources = sources;
    }

    /** 서버가 지금 쓰는 것(데이터 팩 없이 돌면 null — 그때는 내장 목록·내장 정의를 쓴다). */
    public static DynamicRegistries current() { return current; }

    /** 지금 것으로 건다(RegistrySet.current 도 함께). null 이면 내장 목록으로 되돌린다. */
    public static void install(DynamicRegistries r) {
        current = r;
        RegistrySet.install(r == null ? null : r.registries);
    }

    /** 이것이 지금 것이면 내린다(서버 종료·시험 정리). */
    public static void uninstall(DynamicRegistries r) {
        if (current == r) install(null);
    }

    /** 레지스트리 키 → 데이터 팩 폴더("minecraft:wolf_variant" → "wolf_variant", 다른 namespace 는 "ns/path"). */
    static String directory(String registry) {
        ResourceId id = ResourceId.parse(registry);
        return id.namespace().equals("minecraft") ? id.path() : id.namespace() + "/" + id.path();
    }

    /** base(내장 목록)에서 데이터 주도 레지스트리를 rm·플러그인 항목으로 다시 만든다. */
    public static DynamicRegistries load(RegistrySet base, ResourceManager rm, List<Contribution> contributions) {
        return load(base, rm, contributions, null);
    }

    /** 위와 같고, 형식 어댑터(editor, 없으면 null)가 마법부여 항목을 고치거나 더할 수 있다(Paper RegistryEvents.ENCHANTMENT). */
    public static DynamicRegistries load(RegistrySet base, ResourceManager rm, List<Contribution> contributions,
                                         org.domi.furnace.api.registry.RegistryEditor editor) {
        RegistrySet set = base;
        Map<String, Map<String, JsonObject>> defs = new HashMap<>();
        Map<String, Map<String, String>> sources = new HashMap<>();
        for (String registry : DATA_DRIVEN) {
            Map<ResourceId, Def> entries = new TreeMap<>();
            if (contributions != null) {
                for (Contribution c : contributions) {
                    if (!c.registry().equals(registry)) continue;
                    String err = validate(registry, c.json());
                    if (err != null) {
                        log.error("Failed to parse {} from plugin {} ({}): {}", c.id(), c.owner(), registry, err);
                        continue;
                    }
                    entries.put(ResourceId.parse(c.id()), new Def(c.json(), false, "plugin:" + c.owner()));
                }
            }
            String dir = directory(registry);
            String prefix = dir + "/";
            if (rm != null) {
                for (var e : rm.listResources(dir, id -> id.path().endsWith(".json")).entrySet()) {
                    ResourceId file = e.getKey();
                    ResourceId id = file.withPath(file.path().substring(prefix.length(), file.path().length() - ".json".length()));
                    JsonElement json;
                    try (InputStream in = e.getValue().open().get()) {
                        json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                    } catch (Exception ex) {
                        log.error("Failed to parse {} from pack {}", file, e.getValue().packId(), ex);
                        continue;
                    }
                    String err = json.isJsonObject() ? validate(registry, json.getAsJsonObject()) : "not a JSON object";
                    if (err != null) {
                        log.error("Failed to parse {} from pack {}: {}", file, e.getValue().packId(), err);
                        continue;
                    }
                    String pack = e.getValue().packId();
                    entries.put(id, new Def(json.getAsJsonObject(), PackRepository.VANILLA.equals(pack), pack));
                }
            }
            if (editor != null && registry.equals("minecraft:enchantment") && wantsEnchantments(editor)) editEnchantments(entries, editor);
            if (editor != null && registry.equals("minecraft:painting_variant") && wantsPaintingVariants(editor)) editPaintingVariants(entries, editor);
            if (editor != null && registry.equals("minecraft:banner_pattern")) editBannerPatterns(entries, editor);
            if (editor != null && registry.equals("minecraft:damage_type")) editDamageTypes(entries, editor);
            // 내장 목록(바닐라 core 팩)은 늘 있다 — 바닐라 데이터를 읽지 못하고 돌 때(시험 등)도 번호가 클라와 맞게 정의 없이 넣는다
            for (String b : base.entries(registry)) entries.putIfAbsent(ResourceId.parse(b), new Def(null, true, null));
            List<String> ids = new ArrayList<>(entries.size());
            for (ResourceId id : entries.keySet()) ids.add(id.toString());
            Map<String, NbtCompound> data = new LinkedHashMap<>();
            Map<String, JsonObject> d = new LinkedHashMap<>();
            Map<String, String> src = new LinkedHashMap<>();
            for (var e : entries.entrySet()) {
                String id = e.getKey().toString();
                if (e.getValue().json() != null) d.put(id, e.getValue().json());
                if (e.getValue().source() != null) src.put(id, e.getValue().source());
                if (!e.getValue().known()) data.put(id, RegistryNbt.encode(registry, e.getValue().json()));
            }
            set = set.with(registry, ids, data);
            defs.put(registry, Collections.unmodifiableMap(d));
            sources.put(registry, Collections.unmodifiableMap(src));
        }
        return new DynamicRegistries(set.withCore(coreData(defs, rm)), defs, sources);
    }

    /** 위에서 정의를 읽지 않는 동기화 레지스트리(목록은 내장, 내용은 minecraft:core 를 모르는 클라에게만 간다). */
    private static final List<String> CORE_ONLY = List.of("minecraft:worldgen/biome", "minecraft:dimension_type", "minecraft:damage_type");

    /** 바닐라 항목의 전송 데이터: 파일은 지금 읽어 두고(/reload 뒤에도 시작 때 것), NBT 는 처음 필요할 때 한 번 만든다. */
    private static RegistrySet.CoreData coreData(Map<String, Map<String, JsonObject>> defs, ResourceManager rm) {
        Map<String, byte[]> files = new HashMap<>();
        if (rm != null) {
            for (String registry : CORE_ONLY) {
                String dir = directory(registry);
                for (var e : rm.listResources(dir, id -> id.path().endsWith(".json")).entrySet()) {
                    ResourceId file = e.getKey();
                    String id = file.withPath(file.path().substring(dir.length() + 1, file.path().length() - ".json".length())).toString();
                    try (InputStream in = e.getValue().open().get()) {
                        files.put(registry + " " + id, in.readAllBytes());
                    } catch (Exception ex) {
                        log.error("Failed to parse {} from pack {}", file, e.getValue().packId(), ex);
                    }
                }
            }
        }
        Map<String, NbtCompound> made = new java.util.concurrent.ConcurrentHashMap<>();
        return (registry, entry) -> made.computeIfAbsent(registry + " " + entry, key -> {
            JsonObject json = defs.getOrDefault(registry, Map.of()).get(entry);
            byte[] file = json == null ? files.get(key) : null;
            if (file != null) json = JsonParser.parseString(new String(file, StandardCharsets.UTF_8)).getAsJsonObject();
            return json == null ? null : RegistryNbt.encode(registry, json);
        });
    }

    private static final String EDITOR_SOURCE = "plugin:paper-registry-events";

    private static boolean wantsEnchantments(org.domi.furnace.api.registry.RegistryEditor editor) {
        try {
            return editor.wantsEnchantments();
        } catch (RuntimeException e) {
            log.error("A registry editor failed to answer for minecraft:enchantment", e);
            return false;
        }
    }

    /**
     * Paper registerWithListeners / runFreezeListeners: 항목마다 추가 사건(정의를 바꿔 돌려주면 대체)을, 다 읽은 뒤 고정 사건(항목 더하기)을 부른다.
     * 정의를 읽을 수 없는 항목(바닐라 데이터를 못 구한 환경의 내장 항목)은 사건을 건너뛴다. 어댑터가 던지면 오류를 남기고 그 항목은 그대로 둔다.
     */
    private static void editEnchantments(Map<ResourceId, Def> entries, org.domi.furnace.api.registry.RegistryEditor editor) {
        for (var e : new ArrayList<>(entries.entrySet())) {
            Def d = e.getValue();
            if (d.json() == null) continue;
            applyEnchantmentEdit(entries, e.getKey(), d, editor);
        }
        try {
            editor.enchantmentsFreeze(new org.domi.furnace.api.registry.RegistryEditor.EnchantmentAdder() {
                @Override
                public void add(String key, org.domi.furnace.api.registry.EnchantmentDefinition definition) {
                    ResourceId id = ResourceId.tryParse(key);
                    if (id == null) throw new IllegalArgumentException("invalid key (namespace:path): " + key);
                    if (entries.containsKey(id)) throw new IllegalArgumentException("Tried to register a duplicate key: " + id);
                    Def added = new Def(EnchantmentCodec.json(definition), false, EDITOR_SOURCE);
                    entries.put(id, added);
                    applyEnchantmentEdit(entries, id, added, editor);
                }

                @Override
                public boolean contains(String key) {
                    ResourceId id = ResourceId.tryParse(key);
                    return id != null && entries.containsKey(id);
                }

                @Override
                public org.domi.furnace.api.registry.EnchantmentDefinition get(String key) {
                    ResourceId id = ResourceId.tryParse(key);
                    Def def = id == null ? null : entries.get(id);
                    return def == null || def.json() == null ? null : EnchantmentCodec.definition(def.json());
                }
            });
        } catch (RuntimeException e) {
            log.error("A registry editor failed while freezing minecraft:enchantment", e);
        }
    }

    private static void applyEnchantmentEdit(Map<ResourceId, Def> entries, ResourceId id, Def d, org.domi.furnace.api.registry.RegistryEditor editor) {
        try {
            var old = EnchantmentCodec.definition(d.json());
            var edited = editor.enchantmentAdded(id.toString(), old);
            if (edited == null || edited.equals(old)) return;
            JsonObject merged = d.json().deepCopy();   // 효과(effects) 같은 다루지 않는 필드는 그대로 둔다
            for (var f : EnchantmentCodec.json(edited).entrySet()) merged.add(f.getKey(), f.getValue());
            entries.put(id, new Def(merged, false, EDITOR_SOURCE));
        } catch (RuntimeException e) {
            log.error("A registry editor failed on the enchantment {}; it stays as defined", id, e);
        }
    }

    private static boolean wantsPaintingVariants(org.domi.furnace.api.registry.RegistryEditor editor) {
        try {
            return editor.wantsPaintingVariants();
        } catch (RuntimeException e) {
            log.error("A registry editor failed to answer for minecraft:painting_variant", e);
            return false;
        }
    }

    /** {@link #editEnchantments} 와 같은 순서: 항목마다 추가 사건, 다 읽은 뒤 고정 사건. */
    private static void editPaintingVariants(Map<ResourceId, Def> entries, org.domi.furnace.api.registry.RegistryEditor editor) {
        for (var e : new ArrayList<>(entries.entrySet())) {
            if (e.getValue().json() != null) applyPaintingVariantEdit(entries, e.getKey(), e.getValue(), editor);
        }
        try {
            editor.paintingVariantsFreeze(new org.domi.furnace.api.registry.RegistryEditor.PaintingVariantAdder() {
                @Override
                public void add(String key, org.domi.furnace.api.registry.PaintingVariant variant) {
                    ResourceId id = ResourceId.tryParse(key);
                    if (id == null) throw new IllegalArgumentException("invalid key (namespace:path): " + key);
                    if (entries.containsKey(id)) throw new IllegalArgumentException("Tried to register a duplicate key: " + id);
                    Def added = new Def(PaintingVariantCodec.json(variant), false, EDITOR_SOURCE);
                    entries.put(id, added);
                    applyPaintingVariantEdit(entries, id, added, editor);
                }

                @Override
                public boolean contains(String key) {
                    ResourceId id = ResourceId.tryParse(key);
                    return id != null && entries.containsKey(id);
                }

                @Override
                public org.domi.furnace.api.registry.PaintingVariant get(String key) {
                    ResourceId id = ResourceId.tryParse(key);
                    Def def = id == null ? null : entries.get(id);
                    return def == null || def.json() == null ? null : PaintingVariantCodec.definition(def.json());
                }
            });
        } catch (RuntimeException e) {
            log.error("A registry editor failed while freezing minecraft:painting_variant", e);
        }
    }

    private static void applyPaintingVariantEdit(Map<ResourceId, Def> entries, ResourceId id, Def d, org.domi.furnace.api.registry.RegistryEditor editor) {
        try {
            var old = PaintingVariantCodec.definition(d.json());
            var edited = editor.paintingVariantAdded(id.toString(), old);
            if (edited == null || edited.equals(old)) return;
            entries.put(id, new Def(PaintingVariantCodec.json(edited), false, EDITOR_SOURCE));
        } catch (RuntimeException e) {
            log.error("A registry editor failed on the painting variant {}; it stays as defined", id, e);
        }
    }

    private static void editBannerPatterns(Map<ResourceId, Def> entries, org.domi.furnace.api.registry.RegistryEditor editor) {
        editSimple(entries, "banner_pattern", editor::wantsBannerPatterns,
                o -> new org.domi.furnace.api.registry.BannerPatternDefinition(o.get("asset_id").getAsString(), o.get("translation_key").getAsString()),
                p -> {
                    JsonObject o = new JsonObject();
                    o.addProperty("asset_id", p.assetId());
                    o.addProperty("translation_key", p.translationKey());
                    return o;
                },
                editor::bannerPatternAdded, editor::bannerPatternsFreeze);
    }

    private static void editDamageTypes(Map<ResourceId, Def> entries, org.domi.furnace.api.registry.RegistryEditor editor) {
        editSimple(entries, "damage_type", editor::wantsDamageTypes,
                o -> new org.domi.furnace.api.registry.DamageTypeDefinition(o.get("message_id").getAsString(), o.get("exhaustion").getAsFloat(),
                        o.get("scaling").getAsString(), o.has("effects") ? o.get("effects").getAsString() : "hurt",
                        o.has("death_message_type") ? o.get("death_message_type").getAsString() : "default"),
                d -> {
                    JsonObject o = new JsonObject();
                    o.addProperty("message_id", d.messageId());
                    o.addProperty("scaling", d.scaling());
                    o.addProperty("exhaustion", d.exhaustion());
                    if (!d.effects().equals("hurt")) o.addProperty("effects", d.effects());
                    if (!d.deathMessageType().equals("default")) o.addProperty("death_message_type", d.deathMessageType());
                    return o;
                },
                editor::damageTypeAdded, editor::damageTypesFreeze);
    }

    /** {@link #editPaintingVariants} 와 같은 순서(항목마다 추가 사건, 다 읽은 뒤 고정 사건)의 공용 몸. */
    private static <D> void editSimple(Map<ResourceId, Def> entries, String registry, java.util.function.BooleanSupplier wants,
                                       java.util.function.Function<JsonObject, D> decode, java.util.function.Function<D, JsonObject> encode,
                                       java.util.function.BiFunction<String, D, D> added,
                                       java.util.function.Consumer<org.domi.furnace.api.registry.RegistryEditor.Adder<D>> freeze) {
        try {
            if (!wants.getAsBoolean()) return;
        } catch (RuntimeException e) {
            log.error("A registry editor failed to answer for minecraft:{}", registry, e);
            return;
        }
        java.util.function.Consumer<ResourceId> apply = id -> {
            Def def = entries.get(id);
            if (def.json() == null) return;
            try {
                D old = decode.apply(def.json());
                D edited = added.apply(id.toString(), old);
                if (edited != null && !edited.equals(old)) entries.put(id, new Def(encode.apply(edited), false, EDITOR_SOURCE));
            } catch (RuntimeException e) {
                log.error("A registry editor failed on the {} {}; it stays as defined", registry, id, e);
            }
        };
        for (ResourceId id : new ArrayList<>(entries.keySet())) apply.accept(id);
        try {
            freeze.accept(new org.domi.furnace.api.registry.RegistryEditor.Adder<D>() {
                @Override
                public void add(String key, D definition) {
                    ResourceId id = ResourceId.tryParse(key);
                    if (id == null) throw new IllegalArgumentException("invalid key (namespace:path): " + key);
                    if (entries.containsKey(id)) throw new IllegalArgumentException("Tried to register a duplicate key: " + id);
                    entries.put(id, new Def(encode.apply(definition), false, EDITOR_SOURCE));
                    apply.accept(id);
                }

                @Override
                public boolean contains(String key) {
                    ResourceId id = ResourceId.tryParse(key);
                    return id != null && entries.containsKey(id);
                }

                @Override
                public D get(String key) {
                    ResourceId id = ResourceId.tryParse(key);
                    Def def = id == null ? null : entries.get(id);
                    return def == null || def.json() == null ? null : decode.apply(def.json());
                }
            });
        } catch (RuntimeException e) {
            log.error("A registry editor failed while freezing minecraft:{}", registry, e);
        }
    }

    public RegistrySet registries() { return registries; }

    /** 그 레지스트리 항목의 정의(레지스트리 순서). 바닐라 데이터를 읽지 못했으면 바닐라 항목은 빠져 있다(내장 정의를 쓴다). */
    public Map<String, JsonObject> definitions(String registry) { return definitions.getOrDefault(registry, Map.of()); }

    /** 항목 정의(없으면 null). */
    public JsonObject definition(String registry, String id) {
        Map<String, JsonObject> m = definitions.get(registry);
        return m == null ? null : m.get(id);
    }

    /** 항목을 낸 곳: 팩 id 또는 "plugin:<이름>"(없으면 null). */
    public String source(String registry, String id) {
        Map<String, String> m = sources.get(registry);
        return m == null ? null : m.get(id);
    }

    // ------------------------------------------------------------------ 모양 검사(필수 필드·범위만 — 바닐라 코덱의 일부)

    static String validate(String registry, JsonObject o) {
        return switch (registry) {
            case "minecraft:wolf_variant" -> {
                String e = req(o, "assets", "spawn_conditions");
                yield e == null && o.get("assets").isJsonObject() ? req(o.getAsJsonObject("assets"), "wild", "tame", "angry") : e;
            }
            case "minecraft:cat_variant", "minecraft:frog_variant", "minecraft:pig_variant", "minecraft:cow_variant", "minecraft:chicken_variant" ->
                    req(o, "asset_id", "spawn_conditions");
            case "minecraft:wolf_sound_variant" -> req(o, "ambient_sound", "death_sound", "growl_sound", "hurt_sound", "pant_sound", "whine_sound");
            case "minecraft:dialog" -> req(o, "type", "title");
            case "minecraft:test_environment", "minecraft:test_instance" -> req(o, "type");
            case "minecraft:painting_variant" -> {
                String e = req(o, "asset_id", "width", "height");
                if (e != null) yield e;
                yield range(o, "width", 1, 16) != null ? range(o, "width", 1, 16) : range(o, "height", 1, 16);
            }
            case "minecraft:enchantment" -> {
                String e = req(o, "description", "supported_items", "weight", "max_level", "min_cost", "max_cost", "anvil_cost", "slots");
                if (e != null) yield e;
                yield range(o, "weight", 1, 1024) != null ? range(o, "weight", 1, 1024) : range(o, "max_level", 1, 255);
            }
            case "minecraft:banner_pattern" -> req(o, "asset_id", "translation_key");
            case "minecraft:chat_type" -> req(o, "chat", "narration");
            case "minecraft:trim_material" -> req(o, "asset_name", "description");
            case "minecraft:trim_pattern" -> req(o, "asset_id", "description");
            case "minecraft:jukebox_song" -> req(o, "sound_event", "description", "length_in_seconds", "comparator_output");
            case "minecraft:instrument" -> {
                String e = req(o, "sound_event", "use_duration", "range", "description");
                if (e == null) e = positive(o, "use_duration");
                yield e == null ? positive(o, "range") : e;
            }
            default -> null;
        };
    }

    private static String req(JsonObject o, String... keys) {
        for (String k : keys) if (!o.has(k) || o.get(k).isJsonNull()) return "No key " + k + " in MapLike";
        return null;
    }

    /** ExtraCodecs.POSITIVE_FLOAT. */
    private static String positive(JsonObject o, String key) {
        try {
            float v = o.get(key).getAsFloat();
            return v > 0.0F ? null : "Value must be positive: " + v;
        } catch (RuntimeException e) {
            return "Not a number: " + o.get(key);
        }
    }

    private static String range(JsonObject o, String key, int min, int max) {
        try {
            int v = o.get(key).getAsInt();
            return v < min || v > max ? "Value " + v + " outside of range [" + min + ":" + max + "]" : null;
        } catch (RuntimeException e) {
            return "Not a number: " + o.get(key);
        }
    }
}
