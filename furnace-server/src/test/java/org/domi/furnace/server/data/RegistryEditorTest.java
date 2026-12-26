// 형식 어댑터의 레지스트리·태그 고치기 걸이(RegistryEditor): 태그는 풀기 전·푼 뒤에, 마법부여는 항목마다·고정 직전에 끼어든다.
package org.domi.furnace.server.data;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.registry.EnchantmentDefinition;
import org.domi.furnace.api.registry.RegistryEditor;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RegistryEditorTest {

    @TempDir Path tmp;

    private static final List<ResourceId> NAMES = List.of(ResourceId.parse("minecraft:stone"), ResourceId.parse("minecraft:dirt"), ResourceId.parse("minecraft:glass"));
    private static final Map<String, Integer> IDS = Map.of("minecraft:stone", 0, "minecraft:dirt", 1, "minecraft:glass", 2);

    private ResourceManager packs(String... files) throws IOException {
        Path world = tmp.resolve("datapacks");
        DataPackTest.write(world.resolve("a/pack.mcmeta"), DataPackTest.meta(48, ""));
        for (int i = 0; i < files.length; i += 2) DataPackTest.write(world.resolve("a/data/" + files[i]), files[i + 1]);
        PackRepository repo = new PackRepository(null, world);
        repo.reload();
        repo.setSelected(List.of("file/a"));
        return repo.openResourceManager();
    }

    @Test
    void tagEditorSeesTagsBeforeAndAfterFlatteningAndItsEditsAreUsed() throws IOException {
        List<String> log = new ArrayList<>();
        RegistryEditor editor = new RegistryEditor() {
            @Override public boolean wantsTags(String registry) { return registry.equals("minecraft:item"); }

            @Override
            public Map<String, List<TagEntryRef>> preFlatten(String registry, boolean initial, Map<String, List<TagEntryRef>> tags) {
                log.add("pre:" + initial + ":" + tags.keySet());
                // t 에 glass 를 더하고, 새 태그 n 에 #minecraft:t 를 건다(풀기 전이라 중첩 참조가 그대로 풀린다)
                List<TagEntryRef> t = new ArrayList<>(tags.get("minecraft:t"));
                t.add(new TagEntryRef("minecraft:glass", false, true, "Plugin"));
                tags.put("minecraft:t", t);
                tags.put("minecraft:n", List.of(new TagEntryRef("minecraft:t", true, true, "Plugin")));
                return tags;
            }

            @Override
            public Map<String, List<String>> postFlatten(String registry, boolean initial, Map<String, List<String>> tags, Predicate<String> exists) {
                log.add("post:" + initial + ":" + tags.get("minecraft:n") + ":" + exists.test("minecraft:dirt") + exists.test("minecraft:nope"));
                tags.put("minecraft:n", List.of("minecraft:dirt"));   // 푼 뒤에는 원소만 — 통째로 바꾼다
                return tags;
            }
        };
        try (ResourceManager rm = packs("minecraft/tags/items/t.json", "{\"values\":[\"minecraft:stone\"]}")) {
            Map<String, int[]> tags = TagLoader.load(rm, "minecraft:item", id -> IDS.get(id.toString()), NAMES, editor, true);
            assertArrayEquals(new int[] {0, 2}, tags.get("minecraft:t"));
            assertArrayEquals(new int[] {1}, tags.get("minecraft:n"));
            assertEquals(List.of("pre:true:[minecraft:t]", "post:true:[minecraft:stone, minecraft:glass]:truefalse"), log);
            // /reload 면 initial=false
            log.clear();
            TagLoader.load(rm, "minecraft:item", id -> IDS.get(id.toString()), NAMES, editor, false);
            assertTrue(log.get(0).startsWith("pre:false:"), log.toString());
            // 다른 레지스트리는 묻기만 하고 걸이를 부르지 않는다
            log.clear();
            TagLoader.load(rm, "minecraft:block", id -> IDS.get(id.toString()), NAMES, editor, true);
            assertTrue(log.isEmpty(), log.toString());
        }
    }

    @Test
    void aTagEditorThatThrowsLeavesTheDataPackTagsAsTheyWere() throws IOException {
        RegistryEditor editor = new RegistryEditor() {
            @Override public boolean wantsTags(String registry) { return true; }
            @Override public Map<String, List<TagEntryRef>> preFlatten(String r, boolean i, Map<String, List<TagEntryRef>> t) { throw new IllegalStateException("boom"); }
            @Override public Map<String, List<String>> postFlatten(String r, boolean i, Map<String, List<String>> t, Predicate<String> e) { throw new IllegalStateException("boom"); }
        };
        try (ResourceManager rm = packs("minecraft/tags/items/t.json", "{\"values\":[\"minecraft:stone\",\"minecraft:dirt\"]}")) {
            Map<String, int[]> tags = TagLoader.load(rm, "minecraft:item", id -> IDS.get(id.toString()), NAMES, editor, true);
            assertArrayEquals(new int[] {0, 1}, tags.get("minecraft:t"));
        }
    }

    private static final String ENCHANT = """
            {"description":{"text":"Foo"},"supported_items":"#minecraft:enchantable/sword","weight":5,"max_level":3,
             "min_cost":{"base":1,"per_level_above_first":10},"max_cost":{"base":21,"per_level_above_first":10},"anvil_cost":2,"slots":["mainhand"],
             "effects":{"minecraft:damage":[]}}""";

    @Test
    void enchantmentEditorChangesEntriesAndAddsOnFreeze() throws IOException {
        List<String> log = new ArrayList<>();
        RegistryEditor editor = new RegistryEditor() {
            @Override public boolean wantsEnchantments() { return true; }

            @Override
            public EnchantmentDefinition enchantmentAdded(String key, EnchantmentDefinition d) {
                log.add("add:" + key);
                if (key.equals("test:foo")) {
                    return new EnchantmentDefinition(d.description(), d.supportedItems(), d.primaryItems(), d.exclusiveSet(), d.weight(), 7, d.minCost(), d.maxCost(), d.anvilCost(), d.slots());
                }
                return d;
            }

            @Override
            public void enchantmentsFreeze(EnchantmentAdder adder) {
                log.add("freeze:" + adder.contains("test:foo") + adder.contains("test:made"));
                adder.add("test:made", EnchantmentDefinition.builder(Text.text("Made")).supportedItems("minecraft:stick").maxLevel(2).build());
                try {
                    adder.add("test:foo", EnchantmentDefinition.builder(Text.text("Dup")).supportedItems("minecraft:stick").build());
                    log.add("dup:accepted");
                } catch (IllegalArgumentException e) {
                    log.add("dup:rejected");
                }
            }
        };
        RegistrySet builtin = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt");
        try (ResourceManager rm = packs("test/enchantment/foo.json", ENCHANT)) {
            DynamicRegistries d = DynamicRegistries.load(builtin, rm, List.of(), editor);
            assertEquals(List.of("add:test:foo", "freeze:truefalse", "add:test:made", "dup:rejected"), log);
            JsonObject foo = d.definition("minecraft:enchantment", "test:foo");
            assertEquals(7, foo.get("max_level").getAsInt());
            assertNotNull(foo.get("effects"), "다루지 않는 효과는 그대로 남는다");
            assertEquals(2, d.definition("minecraft:enchantment", "test:made").get("max_level").getAsInt());
            assertTrue(d.registries().entries("minecraft:enchantment").contains("test:made"));
            assertTrue(d.registries().hasData("minecraft:enchantment"));
            assertEquals("plugin:paper-registry-events", d.source("minecraft:enchantment", "test:foo"));
        }
    }

    @Test
    void withoutAnEditorNothingChanges() throws IOException {
        RegistrySet builtin = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt");
        try (ResourceManager rm = packs("test/enchantment/foo.json", ENCHANT)) {
            DynamicRegistries d = DynamicRegistries.load(builtin, rm, List.of(), null);
            assertEquals(3, d.definition("minecraft:enchantment", "test:foo").get("max_level").getAsInt());
            assertFalse(d.registries().entries("minecraft:enchantment").contains("test:made"));
        }
    }
}
