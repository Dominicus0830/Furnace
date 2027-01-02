// 데이터 팩의 전리품 표·조건(predicate)·아이템 수정자(item_modifier)와 인챈트 정의(바닐라 ReloadableServerRegistries 의 전리품 부분).
package org.domi.furnace.server.loot;

import com.google.gson.JsonElement;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import org.domi.furnace.server.data.StrictJson;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.data.ResourceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@VanillaPort({
        "net.minecraft.server.ReloadableServerRegistries",
        "net.minecraft.world.level.storage.loot.LootDataType"})
public final class LootData {

    private static final Logger log = LoggerFactory.getLogger(LootData.class);

    private final LootRegistries registries;
    /** 읽기 불가 맵 — 플러그인 편집은 통째로 바꿔 건다({@link #putTable}). */
    private volatile Map<String, LootTable> tables;
    private final Map<String, LootCondition> predicates;
    private final Map<String, LootFunction> modifiers;
    private final Map<String, EnchantmentProvider> enchantmentProviders;

    private LootData(LootRegistries registries, Map<String, LootTable> tables, Map<String, LootCondition> predicates,
                     Map<String, LootFunction> modifiers, Map<String, EnchantmentProvider> enchantmentProviders) {
        this.registries = registries;
        this.tables = tables;
        this.predicates = predicates;
        this.modifiers = modifiers;
        this.enchantmentProviders = enchantmentProviders;
    }

    public static LootData load(ResourceManager rm, LootRegistries regs) {
        return load(rm, regs, null);
    }

    /**
     * enchantments: 시작 때 고정된 마법부여 레지스트리의 정의(레지스트리 순서). null 이거나 비면 rm 의 enchantment/*.json 을 읽는다.
     * 바닐라는 마법부여를 동적 레지스트리로 시작 때 한 번 읽는다 — /reload 로 새 마법부여가 생기지 않는다.
     */
    public static LootData load(ResourceManager rm, LootRegistries regs, Map<String, com.google.gson.JsonObject> enchantments) {
        return load(rm, regs, enchantments, null);
    }

    /** edits: 플러그인이 코드로 등록·고친 전리품 표(없으면 null). */
    public static LootData load(ResourceManager rm, LootRegistries regs, Map<String, com.google.gson.JsonObject> enchantments, LootEdits edits) {
        EntityPredicate.nbtUsed = false;
        EntityPredicate.lookingAtUsed = false;
        EntityPredicate.variantUsed = false;   // 리로드마다 다시 센다(이후 읽는 조건이 켠다)
        // 인챈트 정의 먼저(전리품 함수가 참조). 레지스트리 순서 = 파일 id 순(path → namespace).
        Map<String, ? extends JsonElement> defs = enchantments != null && !enchantments.isEmpty() ? enchantments : read(rm, "enchantment");
        for (var e : defs.entrySet()) {
            try {
                regs.putEnchantment(e.getKey(), Enchantment.parse(e.getKey(), e.getValue().getAsJsonObject(), regs));
            } catch (RuntimeException ex) {
                log.error("Couldn't parse element {}/{} - {}", "minecraft:enchantment", e.getKey(), ex.getMessage());
            }
        }
        Map<String, LootCondition> predicates = parseAll(rm, "predicate", e -> LootCondition.parse(e, regs));
        Map<String, LootFunction> modifiers = parseAll(rm, "item_modifier", e -> LootFunction.parse(e, regs));
        Map<String, JsonElement> tableJson = read(rm, "loot_table");
        if (edits != null) edits.applyTo(tableJson);
        Map<String, LootTable> tables = parse("loot_table", tableJson, e -> LootTable.parse(e.getAsJsonObject(), regs));
        Map<String, EnchantmentProvider> providers = parseAll(rm, "enchantment_provider", e -> EnchantmentProvider.parse(e, regs));
        return new LootData(regs, tables, predicates, modifiers, providers);
    }

    /** 마법 부여 제공자(enchantment_provider/*.json). 없으면 null(바닐라: 아무것도 걸지 않음). */
    public EnchantmentProvider enchantmentProvider(String id) { return enchantmentProviders.get(LootJson.id(id)); }

    private static <T> Map<String, T> parseAll(ResourceManager rm, String dir, Function<JsonElement, T> parser) {
        return parse(dir, read(rm, dir), parser);
    }

    private static <T> Map<String, T> parse(String dir, Map<String, JsonElement> json, Function<JsonElement, T> parser) {
        Map<String, T> out = new LinkedHashMap<>();
        for (var e : json.entrySet()) {
            try {
                out.put(e.getKey(), parser.apply(e.getValue()));
            } catch (RuntimeException ex) {
                log.error("Couldn't parse element {}/{} - {}", "minecraft:" + dir, e.getKey(), ex.getMessage());
            }
        }
        return Collections.unmodifiableMap(out);
    }

    /** 디렉터리의 JSON 전부(파일 id 순). */
    private static Map<String, JsonElement> read(ResourceManager rm, String dir) {
        Map<String, JsonElement> out = new LinkedHashMap<>();
        String prefix = dir + "/";
        for (var e : rm.listResources(dir, id -> id.path().endsWith(".json")).entrySet()) {
            ResourceId file = e.getKey();
            String id = file.withPath(file.path().substring(prefix.length(), file.path().length() - ".json".length())).toString();
            try (InputStream in = e.getValue().open().get()) {
                out.put(id, StrictJson.parse(new InputStreamReader(in, StandardCharsets.UTF_8)));
            } catch (Exception ex) {
                log.error("Couldn't parse data file {} from {}", id, file, ex);
            }
        }
        return out;
    }

    public LootRegistries registries() { return registries; }

    /** 아이템 수정자(item_modifier/*.json). 없으면 null. */
    public LootFunction modifier(String id) { return modifiers.get(LootJson.id(id)); }

    /** 아이템 수정자 id 목록(제안용). */
    public java.util.Set<String> modifierIds() { return modifiers.keySet(); }

    /** 표가 있는가(LootTable.EMPTY 기본값과 구분). */
    public boolean hasTable(String id) { return tables.containsKey(LootJson.id(id)); }

    /** 명령 인자의 인라인 표(JSON 꼴). */
    public LootTable parseTable(JsonElement e) { return LootTable.parse(e.getAsJsonObject(), registries); }

    /** 명령 인자의 인라인 수정자(JSON 꼴, 배열이면 순서대로). */
    public LootFunction parseModifier(JsonElement e) { return LootFunction.parse(e, registries); }

    /** 이 키의 표가 데이터 팩에 실제로 있는가(table 은 없으면 빈 표를 준다). */
    public boolean has(String id) { return tables.containsKey(LootJson.id(id)); }

    /** 표(없으면 빈 표 — 바닐라와 같다). */
    public LootTable table(String id) { return tables.getOrDefault(LootJson.id(id), LootTable.EMPTY); }

    public Map<String, LootTable> tables() { return tables; }

    /** 표 하나를 바꿔 건다(table 이 null 이면 뺀다). 읽는 쪽은 잠금 없이 옛 맵이나 새 맵을 본다. */
    synchronized void putTable(String id, LootTable table) {
        Map<String, LootTable> next = new LinkedHashMap<>(tables);
        if (table == null) next.remove(id);
        else next.put(id, table);
        tables = Collections.unmodifiableMap(next);
    }

    public int size() { return tables.size(); }

    /** 조건(predicate/*.json). 없으면 null. */
    public LootCondition predicate(String id) { return predicates.get(LootJson.id(id)); }

    /** 조건 id 목록(제안용). */
    public java.util.Set<String> predicateIds() { return predicates.keySet(); }

    /** 바닐라 /execute if predicate 의 최상위 평가: 이 조건을 방문 목록에 올리고 시험한다(자기 참조는 참조 지점에서 끊긴다). */
    public boolean test(LootCondition c, LootContext ctx) {
        ctx.pushVisited(c);
        try {
            return c.test(ctx);
        } finally {
            ctx.popVisited(c);
        }
    }

    boolean testPredicate(String id, LootContext ctx) {
        LootCondition c = predicates.get(id);
        if (c == null) {
            log.warn("Tried using unknown predicate {}", id);
            return false;
        }
        if (!ctx.pushVisited(c)) {
            log.warn("Detected infinite loop in loot tables");
            return false;
        }
        try {
            return c.test(ctx);
        } finally {
            ctx.popVisited(c);
        }
    }

    LootStack applyModifier(String id, LootStack s, LootContext ctx) {
        LootFunction f = modifiers.get(id);
        if (f == null) {
            log.warn("Unknown function: {}", id);
            return s;
        }
        if (!ctx.pushVisited(f)) {
            log.warn("Detected infinite loop in loot tables");
            return s;
        }
        try {
            return f.apply(s, ctx);
        } finally {
            ctx.popVisited(f);
        }
    }
}
