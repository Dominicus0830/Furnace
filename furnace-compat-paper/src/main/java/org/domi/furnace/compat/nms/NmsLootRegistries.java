package org.domi.furnace.compat.nms;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import org.domi.furnace.api.Furnace;

/**
 * 다시 읽히는 전리품 레지스트리 셋(바닐라 {@code ReloadableServerRegistries} 의 {@code loot_table}·{@code predicate}·{@code item_modifier} 층).
 * <ul>
 *   <li>전리품 표: 서버가 읽은 표마다 이름 손잡이({@link LootTable#furnaceOf}) — 굴리기는 서버 다리라 바닐라와 같은 난수·조건을 쓴다.
 *       매개변수 집합은 서버가 읽은 {@code type}. 끝에 {@code minecraft:empty} → {@link LootTable#EMPTY}(Paper {@code createUpdatedRegistries}).</li>
 *   <li>조건·아이템 수정자: 데이터 팩 JSON 을 Paper 코덱({@code LootItemCondition.DIRECT_CODEC}·{@code LootItemFunctions.ROOT_CODEC},
 *       껍데기 jar 의 몸통)으로 풀어 넣는다. 못 푼 원소는 바닐라 {@code LootDataType#deserialize} 와 같은 줄로 알리고 뺀다.</li>
 * </ul>
 * 넣는 순서는 Paper 와 같게 파일 id 순으로 {@link HashMap} 에 담은 뒤 그 지도의 순서({@code scanDirectory} → {@code forEach}).
 * 데이터 팩을 다시 읽으면(서버가 돌려주는 JSON 지도 객체가 바뀌면) 다시 만든다. 검증({@code ValidationContext})은 경고 줄만 내므로 하지 않는다(가정: 관측 차이 없음).
 */
public final class NmsLootRegistries {

    private NmsLootRegistries() {}

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("net.minecraft.world.level.storage.loot.LootDataType");

    private record Built(Furnace server, Map<String, String> source, Registry<?> registry) {}

    private static volatile Built tables, predicates, modifiers;

    /** 레지스트리 이름(minecraft:loot_table 등)의 레지스트리, 모르는 이름이면 null. 서버가 없으면 빈 레지스트리. */
    public static Registry<?> registry(String name) {
        return switch (name) {
            case "minecraft:loot_table" -> tables();
            case "minecraft:predicate" -> predicates();
            case "minecraft:item_modifier" -> modifiers();
            default -> null;
        };
    }

    static Registry<?> tables() {
        Furnace server = Furnace.serverOrNull();
        Map<String, String> src = json(server, "loot_table");
        Built b = tables;
        if (b != null && b.server() == server && b.source() == src) return b.registry();
        synchronized (NmsLootRegistries.class) {
            b = tables;
            if (b != null && b.server() == server && b.source() == src) return b.registry();
            NmsMappedRegistry<Object> r = new NmsMappedRegistry<>(key("loot_table"));
            if (server != null) {
                var bridge = NmsChunks.bridge();
                for (ResourceLocation id : paperOrder(src).keySet()) {
                    String s = id.toString();
                    if (!bridge.lootTableExists(s)) continue;   // 서버가 못 읽은 표는 Paper 처럼 레지스트리에 없다
                    r.add(id, LootTable.furnaceOf(s, LootContextParamSets.furnaceByName(bridge.lootParamSet(s))));
                }
            }
            if (r.getHolder(ResourceLocation.withDefaultNamespace("empty")).isEmpty()) r.add(ResourceLocation.withDefaultNamespace("empty"), LootTable.EMPTY);
            tables = new Built(server, src, r);
            return r;
        }
    }

    static Registry<?> predicates() {
        return decoded("predicate", () -> predicates, v -> predicates = v,
                "net.minecraft.world.level.storage.loot.predicates.LootItemCondition", "DIRECT_CODEC");
    }

    static Registry<?> modifiers() {
        return decoded("item_modifier", () -> modifiers, v -> modifiers = v,
                "net.minecraft.world.level.storage.loot.functions.LootItemFunctions", "ROOT_CODEC");
    }

    private static Registry<?> decoded(String dir, java.util.function.Supplier<Built> get, java.util.function.Consumer<Built> set, String codecOwner, String codecField) {
        Furnace server = Furnace.serverOrNull();
        Map<String, String> src = json(server, dir);
        Built b = get.get();
        if (b != null && b.server() == server && b.source() == src) return b.registry();
        synchronized (NmsLootRegistries.class) {
            b = get.get();
            if (b != null && b.server() == server && b.source() == src) return b.registry();
            NmsMappedRegistry<Object> r = new NmsMappedRegistry<>(key(dir));
            if (!src.isEmpty()) Lib.decodeInto(r, paperOrder(src), dir, codecOwner, codecField);
            set.accept(new Built(server, src, r));
            return r;
        }
    }

    /** Paper {@code scanDirectory}: 파일 id 순으로 HashMap 에 넣고, 등록은 그 지도의 forEach 순서. 못 읽는 JSON 은 바닐라 줄로 알리고 뺀다. */
    private static Map<ResourceLocation, JsonElement> paperOrder(Map<String, String> src) {
        Map<ResourceLocation, JsonElement> out = new HashMap<>();
        src.forEach((id, text) -> {
            try {
                out.put(ResourceLocation.parse(id), JsonParser.parseString(text));
            } catch (RuntimeException e) {
                org.slf4j.LoggerFactory.getLogger("net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener")
                        .error("Couldn't parse data file {} from {}", id, id, e);
            }
        });
        return out;
    }

    private static Map<String, String> json(Furnace server, String dir) {
        return server == null ? Map.of() : org.domi.furnace.compat.CompatInternals.of(server).registries().dataPackJson(dir);
    }

    @SuppressWarnings("unchecked")
    private static ResourceKey<Registry<Object>> key(String name) {
        return (ResourceKey<Registry<Object>>) (ResourceKey<?>) ResourceKey.createRegistryKey(ResourceLocation.withDefaultNamespace(name));
    }

    /**
     * DataFixerUpper 를 몸통에서 쓰는 부분(코덱으로 풀기). DFU 는 그것을 쓰는 플러그인이 있을 때만 서버가 붙이므로, 위 클래스가 DFU 없이도
     * 링크되게 따로 뗀다({@code CompatLinkTest} — {@code $Lib} 만 실패 허용).
     */
    static final class Lib {

        private Lib() {}

        static void decodeInto(NmsMappedRegistry<Object> r, Map<ResourceLocation, JsonElement> src, String dir, String codecOwner, String codecField) {
            com.mojang.serialization.Codec<Object> codec = codec(codecOwner, codecField);
            RegistryOps<JsonElement> ops = RegistryOps.create(jsonOps(), net.minecraft.core.RegistryAccess.SERVER);
            src.forEach((id, json) -> {
                var result = codec.parse(ops, json);
                result.error().ifPresent(e -> LOGGER.error("Couldn't parse element {}/{} - {}", "minecraft:" + dir, id, e.message()));
                result.result().ifPresent(v -> r.add(id, v));
            });
        }

        /** DFU JsonOps.INSTANCE — 호환 모듈은 DFU 대역(JsonOps 없음)으로 컴파일하므로 실행 때 붙은 진짜 DFU 에서 반사로 읽는다. */
        @SuppressWarnings("unchecked")
        private static com.mojang.serialization.DynamicOps<JsonElement> jsonOps() {
            try {
                return (com.mojang.serialization.DynamicOps<JsonElement>) Class.forName("com.mojang.serialization.JsonOps", true, NmsLootRegistries.class.getClassLoader())
                        .getField("INSTANCE").get(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("DFU JsonOps is not on the class path", e);
            }
        }

        /** 코덱 정적 필드(껍데기 jar 의 Paper 값). 인터페이스·껍데기 멤버라 손 코드가 이름으로 못 써서 한 번 반사로 읽는다. */
        @SuppressWarnings("unchecked")
        private static com.mojang.serialization.Codec<Object> codec(String owner, String field) {
            try {
                return (com.mojang.serialization.Codec<Object>) Class.forName(owner, true, NmsLootRegistries.class.getClassLoader()).getField(field).get(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("loot codec " + owner + "." + field + " is not in the shell jar", e);
            }
        }
    }
}
