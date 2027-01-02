// 게임 레지스트리 훅(LifecycleEvents.GAME_REGISTRIES)의 데이터 주도 몫(GameRegistryStore.Registrar 가 넘긴다): 타입 있는 정의를 데이터 팩 JSON 꼴로 바꿔
// DynamicRegistries 에 넘긴다. 태그 더하기는 플러그인별로 들고 있다가 데이터를 읽을 때마다(시작·/reload) 넘기고, 플러그인이 꺼지면 뺀다.
package org.domi.furnace.server.plugin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.domi.furnace.api.plugin.PluginDescription;
import org.domi.furnace.api.registry.EnchantmentDefinition;
import org.domi.furnace.api.registry.PaintingVariant;
import org.domi.furnace.api.registry.WolfVariant;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.data.DynamicRegistries;
import org.domi.furnace.server.data.ResourceId;

final class GameRegistryHooks {

    private final List<DataPackManager.TagAddition> tags = new CopyOnWriteArrayList<>();

    /** 지금 남아 있는 플러그인 태그 더하기(등록 순). */
    List<DataPackManager.TagAddition> tagAdditions() { return List.copyOf(tags); }

    void removeOwner(String owner) { tags.removeIf(t -> t.owner().equals(owner)); }

    /** 그 플러그인의 등록기. 더한 항목은 out 에 모인다. */
    DataRegistrar registrar(PluginDescription d, List<DynamicRegistries.Contribution> out) {
        return new DataRegistrar(d, out);
    }

    final class DataRegistrar {
        private final PluginDescription d;
        private final List<DynamicRegistries.Contribution> out;

        DataRegistrar(PluginDescription d, List<DynamicRegistries.Contribution> out) {
            this.d = d;
            this.out = out;
        }

        private String ownKey(String key) {
            if (key == null) throw new NullPointerException("key");
            if (key.indexOf(':') < 0) key = d.namespace() + ":" + key;   // 바이옴·차원 타입처럼 namespace 를 붙인다
            ResourceId id = ResourceId.tryParse(key);
            if (id == null) throw new IllegalArgumentException("invalid key (namespace:path): " + key);
            if (!id.namespace().equals(d.namespace())) {
                throw new IllegalArgumentException("the key namespace must be your own plugin namespace (" + d.namespace() + "): " + key);
            }
            return id.toString();
        }

        private void add(String registry, String key, JsonObject json) {
            String k = ownKey(key);
            for (var c : out) {
                if (c.registry().equals(registry) && c.id().equals(k)) throw new IllegalArgumentException("entry already added: " + registry + " " + k);
            }
            out.add(new DynamicRegistries.Contribution(d.name(), registry, k, json));
        }

        public void wolfVariant(String key, WolfVariant v) {
            JsonObject o = new JsonObject();
            JsonObject assets = new JsonObject();
            assets.addProperty("wild", id(v.wildTexture()));
            assets.addProperty("tame", id(v.tameTexture()));
            assets.addProperty("angry", id(v.angryTexture()));
            o.add("assets", assets);
            // 1.21.8 spawn_conditions: 바이옴이 있으면 우선순위 1 의 바이옴 조건, 없으면 아무 데서나(우선순위 0)
            JsonObject spawn = new JsonObject();
            if (!v.biomes().isEmpty()) {
                JsonObject condition = new JsonObject();
                condition.addProperty("type", "minecraft:biome");
                condition.add("biomes", holderSet(v.biomes()));
                spawn.add("condition", condition);
            }
            spawn.addProperty("priority", v.biomes().isEmpty() ? 0 : 1);
            com.google.gson.JsonArray conditions = new com.google.gson.JsonArray();
            conditions.add(spawn);
            o.add("spawn_conditions", conditions);
            add("minecraft:wolf_variant", key, o);
        }

        public void paintingVariant(String key, PaintingVariant v) {
            id(v.assetId());
            add("minecraft:painting_variant", key, org.domi.furnace.server.data.PaintingVariantCodec.json(v));
        }

        public void enchantment(String key, EnchantmentDefinition e) {
            add("minecraft:enchantment", key, enchantmentJson(e));
        }

        public void json(String registry, String key, String json) {
            String reg = ResourceId.parse(registry).toString();
            if (!DynamicRegistries.DATA_DRIVEN.contains(reg)) throw new IllegalArgumentException("this registry does not accept entries: " + registry);
            JsonElement e;
            try {
                e = JsonParser.parseString(json);
            } catch (RuntimeException ex) {
                throw new IllegalArgumentException("could not read the JSON: " + ex.getMessage(), ex);
            }
            if (!e.isJsonObject()) throw new IllegalArgumentException("not a JSON object");
            add(reg, key, e.getAsJsonObject());
        }

        public void addToTag(String registry, String tag, String... entries) {
            String reg = ResourceId.parse(registry).toString();
            if (!org.domi.furnace.server.data.TagRegistries.SYNCED.contains(reg)) {
                throw new IllegalArgumentException("this registry does not send tags: " + registry);
            }
            ResourceId t = ResourceId.tryParse(tag.startsWith("#") ? tag.substring(1) : tag);
            if (t == null) throw new IllegalArgumentException("invalid tag id: " + tag);
            List<String> list = new ArrayList<>();
            for (String e : entries) list.add(id(e));
            tags.add(new DataPackManager.TagAddition(d.name(), reg, t.toString(), List.copyOf(list)));
        }
    }

    private static String id(String s) {
        ResourceId id = ResourceId.tryParse(s);
        if (id == null) throw new IllegalArgumentException("invalid id: " + s);
        return id.toString();
    }

    /** 바닐라 HolderSet 꼴: 태그 하나면 "#tag" 문자열, 아니면 id 목록. */
    static JsonElement holderSet(List<String> set) {
        if (set.size() == 1 && set.get(0).startsWith("#")) return new com.google.gson.JsonPrimitive("#" + id(set.get(0).substring(1)));
        JsonArray a = new JsonArray();
        for (String s : set) a.add(id(s));
        return a;
    }

    static JsonObject enchantmentJson(EnchantmentDefinition e) { return org.domi.furnace.server.data.EnchantmentCodec.json(e); }

    /** {@link #enchantmentJson} 의 반대: 데이터 팩·플러그인 정의 JSON(효과는 버림) → 정의. 묶음은 적힌 꼴 그대로(태그면 "#…" 하나). */
    static EnchantmentDefinition enchantmentDefinition(JsonObject o) { return org.domi.furnace.server.data.EnchantmentCodec.definition(o); }
}
