package org.domi.furnace.compat.nms;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.util.AbstractMap;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootDataId;
import net.minecraft.world.level.storage.loot.LootDataManager;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import org.domi.furnace.api.Furnace;

/**
 * 서버가 읽은 전리품 자료를 비추는 {@code LootDataManager}({@code MinecraftServer#getLootData}).
 * <ul>
 *   <li>전리품 표: 서버가 읽은 표마다 이름 손잡이({@link LootTable#furnaceOf}) — 굴리기는 서버 다리라 바닐라와 같은 난수·조건을 쓴다.
 *       매개변수 집합은 서버가 읽은 {@code type}. {@code minecraft:empty} 는 {@link LootTable#EMPTY} 이고 이름 목록에는 없다(Paper {@code apply}).</li>
 *   <li>조건·아이템 수정자: 데이터 팩 JSON 을 Paper {@code LootDataType#deserialize}(껍데기 jar 의 몸통)로 푼다. 못 푼 것은 그 몸통이 바닐라 줄로 알린다.</li>
 * </ul>
 * 이름 순서는 Paper 와 같게 파일 id 순으로 {@link HashMap} 에 담은 지도의 순서다. 데이터 팩을 다시 읽으면(서버가 돌려주는 JSON 지도 객체가 바뀌면)
 * 다시 만든다. 검증({@code ValidationContext})은 경고 줄만 내므로 하지 않는다(가정: 관측 차이 없음).
 */
public final class NmsLootData extends LootDataManager {
    private static volatile NmsLootData shared;

    /** 한 종류의 지금 내용(서버와 원문 지도가 같으면 같은 벌). */
    private record Built(Furnace server, Map<String, String> source, Map<ResourceLocation, Object> elements, Map<Object, ResourceLocation> keys) {}

    private volatile Built tables, predicates, modifiers;

    private NmsLootData() { this.lootTableToKey = new KeyView(); }

    /** 서버 하나에 하나(축소 빌드의 틀 생성자는 던지므로 처음 부를 때 만든다). */
    public static NmsLootData shared() {
        NmsLootData d = shared;
        if (d != null) return d;
        synchronized (NmsLootData.class) {
            if (shared == null) shared = new NmsLootData();
            return shared;
        }
    }

    /** 데이터 팩에 있는 표의 이름. 플러그인이 만들고 넣지 않은 표면 null. */
    public static ResourceLocation nameOf(LootTable table) { return table == LootTable.EMPTY ? EMPTY : shared().of(LootDataType.TABLE).keys().get(table); }

    @SuppressWarnings("unchecked")
    @Override
    public <T> T getElement(LootDataId<T> key) {
        if (key.type() == LootDataType.TABLE && key.location().equals(EMPTY)) return (T) LootTable.EMPTY;
        return (T) of(key.type()).elements().get(key.location());
    }

    @Override
    public Collection<ResourceLocation> getKeys(LootDataType<?> type) { return Collections.unmodifiableSet(of(type).elements().keySet()); }

    private static final ResourceLocation EMPTY = new ResourceLocation("empty");

    private Built of(LootDataType<?> type) {
        if (type == LootDataType.TABLE) return tables = build(tables, "loot_tables", null);
        if (type == LootDataType.PREDICATE) return predicates = build(predicates, "predicates", type);
        return modifiers = build(modifiers, "item_modifiers", type);
    }

    /** @param type 껍데기 몸통으로 풀 종류. null 이면 서버 표의 이름 손잡이 */
    private Built build(Built old, String dir, LootDataType<?> type) {
        Furnace server = Furnace.serverOrNull();
        Map<String, String> src = server == null ? Map.of() : org.domi.furnace.compat.CompatInternals.of(server).registries().dataPackJson(dir);
        if (old != null && old.server() == server && old.source() == src) return old;
        Map<ResourceLocation, Object> elements = new HashMap<>();
        if (type == null) {
            var bridge = src.isEmpty() ? null : NmsChunks.bridge();
            for (ResourceLocation id : json(src).keySet()) {
                String s = id.toString();
                // 서버가 못 읽은 표는 Paper 처럼 없다. minecraft:empty 는 데이터 팩이 바꿀 수 없다
                if (!id.equals(EMPTY) && bridge.lootTableExists(s)) elements.put(id, LootTable.furnaceOf(s, LootContextParamSets.furnaceByName(bridge.lootParamSet(s))));
            }
        } else {
            json(src).forEach((id, json) -> type.deserialize(id, json).ifPresent(v -> elements.put(id, v)));
        }
        Map<Object, ResourceLocation> keys = new java.util.IdentityHashMap<>();
        elements.forEach((id, v) -> keys.put(v, id));
        return new Built(server, src, elements, keys);
    }

    /** 못 읽는 JSON 은 바닐라 줄로 알리고 뺀다. */
    private static Map<ResourceLocation, JsonElement> json(Map<String, String> src) {
        Map<ResourceLocation, JsonElement> out = new HashMap<>();
        src.forEach((id, text) -> {
            try {
                out.put(new ResourceLocation(id), JsonParser.parseString(text));
            } catch (RuntimeException e) {
                org.slf4j.LoggerFactory.getLogger("net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener")
                        .error("Couldn't parse data file {} from {}", id, id, e);
            }
        });
        return out;
    }

    /** CraftBukkit 공개 칸 {@code lootTableToKey}: 요소 → 이름(늘 지금 내용). */
    private final class KeyView extends AbstractMap<Object, ResourceLocation> {
        private List<LootDataType<?>> types() { return List.of(LootDataType.TABLE, LootDataType.PREDICATE, LootDataType.MODIFIER); }

        @Override
        public ResourceLocation get(Object element) {
            if (element == LootTable.EMPTY) return EMPTY;
            for (LootDataType<?> t : types()) {
                ResourceLocation id = of(t).keys().get(element);
                if (id != null) return id;
            }
            return null;
        }

        @Override public boolean containsKey(Object element) { return get(element) != null; }

        @Override
        public Set<Entry<Object, ResourceLocation>> entrySet() {
            Map<Object, ResourceLocation> all = new java.util.IdentityHashMap<>();
            for (LootDataType<?> t : types()) all.putAll(of(t).keys());
            all.put(LootTable.EMPTY, EMPTY);
            return Collections.unmodifiableMap(all).entrySet();
        }
    }
}
