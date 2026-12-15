package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.data.EnchantmentRegistryEntry;
import io.papermc.paper.registry.data.GameEventRegistryEntry;
import io.papermc.paper.registry.keys.ItemTypeKeys;
import io.papermc.paper.registry.keys.tags.ItemTypeTagKeys;
import io.papermc.paper.registry.set.RegistrySet;
import io.papermc.paper.registry.tag.TagKey;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import org.bukkit.GameEvent;
import org.bukkit.NamespacedKey;
import org.domi.furnace.api.registry.EnchantmentDefinition;
import org.domi.furnace.api.registry.RegistryEditor;
import org.domi.furnace.compat.lifecycle.PaperRegistryEditor;
import org.domi.furnace.compat.paper.fixtures.CommandProbe;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper 수명주기 4단계: LifecycleEvents.TAGS(풀기 전·푼 뒤)와 RegistryEvents(마법부여·게임 이벤트 항목 추가·고정). */
class PaperRegistryEventsTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() {
        CommandProbe.LOG.clear();
    }

    /** 이 시험이 더한 게임 이벤트(test 이름공간)를 지운다 — 목록은 JVM 안에서 하나라 다른 시험(TagParityTest 의 60종 검사)에 새지 않게. */
    @org.junit.jupiter.api.AfterEach
    @SuppressWarnings("unchecked")
    void removePluginGameEvents() throws Exception {
        java.lang.reflect.Field f = GameEvent.class.getDeclaredField("BY_KEY");
        f.setAccessible(true);
        ((Map<NamespacedKey, GameEvent>) f.get(null)).keySet().removeIf(k -> k.getNamespace().equals("test"));
    }

    // ------------------------------------------------------------------ 값 형식

    @Test
    void keysTypedKeysAndSetsBehaveLikePaper() {
        assertEquals("minecraft:enchantment", RegistryKey.ENCHANTMENT.key().asString());
        assertEquals("minecraft:worldgen/biome", RegistryKey.BIOME.key().asString());
        assertSame(RegistryKey.ITEM, RegistryKey.ITEM);
        assertFalse(RegistryKey.ITEM.equals(RegistryKey.BLOCK));
        TypedKey<org.bukkit.inventory.ItemType> a = TypedKey.create(RegistryKey.ITEM, Key.key("minecraft:stone"));
        assertEquals(a, ItemTypeKeys.STONE);
        assertEquals(a.hashCode(), ItemTypeKeys.STONE.hashCode());
        assertEquals("TypedKeyImpl[key=minecraft:stone, registryKey=RegistryKeyImpl[key=minecraft:item]]", a.toString());
        TagKey<org.bukkit.inventory.ItemType> tag = TagKey.create(RegistryKey.ITEM, Key.key("test:t"));
        assertEquals(tag, TagKey.create(RegistryKey.ITEM, Key.key("test:t")));
        assertEquals(RegistryKey.ITEM, tag.registryKey());
        assertEquals("minecraft:enchantable/sword", ItemTypeTagKeys.ENCHANTABLE_SWORD.key().asString());
        // 키 모음: 키로 만들고, 값으로 풀고, 값으로도 만든다
        var set = RegistrySet.keySet(RegistryKey.ITEM, ItemTypeKeys.STONE, ItemTypeKeys.DIRT);
        assertEquals(2, set.size());
        assertTrue(set.contains(ItemTypeKeys.STONE));
        var items = set.resolve(RegistryAccess.registryAccess().getRegistry(RegistryKey.ITEM));
        assertEquals(List.of(org.bukkit.Material.STONE, org.bukkit.Material.DIRT), items.stream().map(i -> i.asMaterial()).toList());
        var byValue = RegistrySet.keySetFromValues(RegistryKey.ITEM, items);
        assertEquals(set.values(), byValue.values());
        assertSame(org.bukkit.Registry.ENCHANTMENT, RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT));
        assertSame(org.bukkit.Registry.ENCHANTMENT, RegistryAccess.registryAccess().getRegistry(org.bukkit.enchantments.Enchantment.class));
    }

    @Test
    void enchantmentBuilderChecksArgumentsAndConfiguration() {
        var b = new io.papermc.paper.registry.data.PaperEnchantmentRegistryEntry.PaperBuilder();
        assertEquals("description has not been configured", assertThrows(IllegalStateException.class, b::description).getMessage());
        assertEquals("argument weight must be [1, 1024]", assertThrows(IllegalArgumentException.class, () -> b.weight(0)).getMessage());
        assertEquals("argument maxLevel must be [1, 255]", assertThrows(IllegalArgumentException.class, () -> b.maxLevel(256)).getMessage());
        assertEquals("argument description cannot be null", assertThrows(IllegalArgumentException.class, () -> b.description(null)).getMessage());
        assertEquals("anvilCost must be non-negative", assertThrows(IllegalArgumentException.class, () -> b.anvilCost(-1)).getMessage());
        assertTrue(b.exclusiveWith().isEmpty());
        assertEquals("supportedItems has not been configured", assertThrows(IllegalStateException.class, b::toDefinition).getMessage());
        var cost = EnchantmentRegistryEntry.EnchantmentCost.of(5, 3);
        assertEquals(5, cost.baseCost());
        assertEquals(3, cost.additionalPerLevelCost());
        assertEquals("argument range must be [0,+inf)", assertThrows(IllegalArgumentException.class, () -> new io.papermc.paper.registry.data.PaperGameEventRegistryEntry.PaperBuilder().range(-1)).getMessage());
    }

    // ------------------------------------------------------------------ 사건

    private static final String BOOT = """
            package ev;
            import io.papermc.paper.plugin.bootstrap.*;
            import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
            import io.papermc.paper.registry.*;
            import io.papermc.paper.registry.event.RegistryEvents;
            import io.papermc.paper.registry.keys.*;
            import io.papermc.paper.registry.keys.tags.*;
            import io.papermc.paper.registry.tag.TagKey;
            import io.papermc.paper.tag.TagEntry;
            import java.util.List;
            import net.kyori.adventure.key.Key;
            import net.kyori.adventure.text.Component;
            import org.bukkit.plugin.java.JavaPlugin;
            import org.domi.furnace.compat.paper.fixtures.CommandProbe;
            public final class Boot implements PluginBootstrap {
                @Override public void bootstrap(BootstrapContext ctx) {
                    var lm = ctx.getLifecycleManager();
                    TagKey<org.bukkit.inventory.ItemType> mine = TagKey.create(RegistryKey.ITEM, Key.key("test:mine"));
                    lm.registerEventHandler(LifecycleEvents.TAGS.preFlatten(RegistryKey.ITEM), e -> {
                        var r = e.registrar();
                        CommandProbe.LOG.add("pre:" + e.cause() + ":" + r.registryKey().key().asString() + ":" + r.hasTag(mine));
                        r.setTag(mine, List.of(TagEntry.valueEntry(ItemTypeKeys.STONE), TagEntry.tagEntry(ItemTypeTagKeys.ENCHANTABLE_SWORD, false)));
                        r.addToTag(mine, List.of(TagEntry.valueEntry(ItemTypeKeys.DIRT, false)));
                        CommandProbe.LOG.add("pre:tag:" + r.getTag(mine).stream().map(x -> (x.isTag() ? "#" : "") + x.key().asString() + (x.isRequired() ? "" : "?")).toList());
                        try { r.getTag(TagKey.create(RegistryKey.ITEM, Key.key("test:none"))); } catch (java.util.NoSuchElementException x) { CommandProbe.LOG.add("pre:none:" + x.getMessage()); }
                    });
                    lm.registerEventHandler(LifecycleEvents.TAGS.postFlatten(RegistryKey.ITEM).newHandler(e -> {
                        var r = e.registrar();
                        CommandProbe.LOG.add("post:" + e.cause() + ":" + r.getTag(mine).stream().map(x -> x.key().asString()).toList());
                        r.addToTag(mine, List.of(ItemTypeKeys.GLASS));
                        try { r.addToTag(mine, List.of(TypedKey.create(RegistryKey.ITEM, Key.key("test:missing")))); }
                        catch (IllegalArgumentException x) { CommandProbe.LOG.add("post:missing:" + x.getMessage()); }
                    }));
                    lm.registerEventHandler(RegistryEvents.ENCHANTMENT.entryAdd().newHandler(e -> {
                        CommandProbe.LOG.add("add:" + e.key().key().asString() + ":" + e.builder().maxLevel());
                        if (e.key().key().asString().equals("test:foo")) e.builder().maxLevel(9).supportedItems(e.getOrCreateTag(ItemTypeTagKeys.ENCHANTABLE_SWORD));
                    }).filter(k -> k.key().namespace().equals("test")).priority(5));
                    lm.registerEventHandler(RegistryEvents.ENCHANTMENT.entryAdd().newHandler(e -> CommandProbe.LOG.add("add:first:" + e.key().key().asString())).priority(-1));
                    lm.registerEventHandler(RegistryEvents.ENCHANTMENT.freeze().newHandler(e -> {
                        e.registry().register(TypedKey.create(RegistryKey.ENCHANTMENT, Key.key("test:made")), b -> b
                            .description(Component.text("Made")).supportedItems(e.getOrCreateTag(ItemTypeTagKeys.ENCHANTABLE_SWORD))
                            .weight(3).maxLevel(2).minimumCost(io.papermc.paper.registry.data.EnchantmentRegistryEntry.EnchantmentCost.of(1, 10))
                            .maximumCost(io.papermc.paper.registry.data.EnchantmentRegistryEntry.EnchantmentCost.of(21, 10)).anvilCost(4)
                            .activeSlots(org.bukkit.inventory.EquipmentSlotGroup.MAINHAND));
                        try { e.registry().register(TypedKey.create(RegistryKey.ENCHANTMENT, Key.key("test:bad")), b -> b.weight(3)); }
                        catch (IllegalStateException x) { CommandProbe.LOG.add("freeze:bad:" + x.getMessage()); }
                        CommandProbe.LOG.add("freeze:done");
                    }));
                    lm.registerEventHandler(RegistryEvents.GAME_EVENT.entryAdd().newHandler(e -> {
                        if (e.key().key().asString().equals("minecraft:block_place")) CommandProbe.LOG.add("ge:add:" + e.builder().range());
                        if (e.key().key().asString().equals("test:ping")) CommandProbe.LOG.add("ge:added:" + e.builder().range());
                    }));
                    lm.registerEventHandler(RegistryEvents.GAME_EVENT.freeze().newHandler(e -> {
                        e.registry().register(TypedKey.create(RegistryKey.GAME_EVENT, Key.key("test:ping")), b -> b.range(7));
                        CommandProbe.LOG.add("ge:freeze");
                    }));
                }
                @Override public JavaPlugin createPlugin(PluginProviderContext ctx) { return new Main(); }
            }
            """;

    private static final String MAIN = """
            package ev;
            import org.bukkit.plugin.java.JavaPlugin;
            public final class Main extends JavaPlugin { }
            """;

    private static int pings;
    private String ping;

    private Path jar() throws Exception {
        ping = "ping" + (++pings);   // 게임 이벤트 목록은 JVM 안에서 하나라 시험마다 다른 키를 쓴다
        return JarCompiler.jar(tmp.resolve("ev.jar"), "paper-plugin.yml", """
                name: Ev
                version: '1'
                main: ev.Main
                api-version: '1.21'
                bootstrapper: ev.Boot
                """, Map.of("ev.Boot", BOOT.replace("test:ping", "test:" + ping), "ev.Main", MAIN), Set.of(), List.of());
    }

    @Test
    void tagHandlersSeeAndEditTagsLikePaper() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar()).start()) {
            assertNotNull(server.plugin("Ev"));
            RegistryEditor editor = PaperRegistryEditor.INSTANCE;
            assertTrue(editor.wantsTags("minecraft:item"));
            assertFalse(editor.wantsTags("minecraft:block"), "처리기가 없는 레지스트리는 묻기만 한다");
            assertFalse(editor.wantsTags("minecraft:point_of_interest_type"), "API 키가 없는 레지스트리");
            Map<String, List<RegistryEditor.TagEntryRef>> pre = new LinkedHashMap<>();
            pre.put("minecraft:other", List.of(new RegistryEditor.TagEntryRef("minecraft:stone", false, true, "pack")));
            var out = editor.preFlatten("minecraft:item", true, pre);
            assertEquals(List.of("test:mine", "minecraft:other").stream().sorted().toList(), out.keySet().stream().sorted().toList());
            var mine = out.get("test:mine");
            assertEquals(List.of(new RegistryEditor.TagEntryRef("minecraft:stone", false, true, "Ev v1"),
                    new RegistryEditor.TagEntryRef("minecraft:enchantable/sword", true, false, "Ev v1"),
                    new RegistryEditor.TagEntryRef("minecraft:dirt", false, false, "Ev v1")), mine);
            Map<String, List<String>> post = new LinkedHashMap<>();
            post.put("test:mine", List.of("minecraft:stone", "minecraft:dirt"));
            var post2 = editor.postFlatten("minecraft:item", false, post, id -> !id.equals("test:missing"));
            assertEquals(List.of("minecraft:stone", "minecraft:dirt", "minecraft:glass"), post2.get("test:mine"));
            List<String> log = CommandProbe.LOG;
            assertTrue(log.contains("pre:INITIAL:minecraft:item:false"), log.toString());
            assertTrue(log.contains("pre:tag:[minecraft:stone, #minecraft:enchantable/sword?, minecraft:dirt?]"), log.toString());
            assertTrue(log.contains("pre:none:Tag TagKey{test:none (RegistryKeyImpl[key=minecraft:item])} is not present"), log.toString());
            assertTrue(log.contains("post:RELOAD:[minecraft:stone, minecraft:dirt]"), log.toString());
            assertTrue(log.stream().anyMatch(l -> l.startsWith("post:missing:TypedKeyImpl[key=test:missing, registryKey=RegistryKeyImpl[key=minecraft:item]] doesn't exist")), log.toString());
        }
    }

    @Test
    void enchantmentAndGameEventHandlersRunInPaperOrder() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(jar()).start()) {
            // 부트스트랩이 끝난 직후 게임 이벤트 사건: 내장 항목마다 추가 → 고정에서 더함(더한 항목도 추가 사건을 받는다)
            List<String> log = new ArrayList<>(CommandProbe.LOG);
            assertTrue(log.indexOf("ge:add:" + GameEvent.BLOCK_PLACE.getRange()) >= 0, log.toString());
            assertTrue(log.indexOf("ge:freeze") > log.indexOf("ge:add:" + GameEvent.BLOCK_PLACE.getRange()), log.toString());
            assertTrue(log.contains("ge:added:7"), log.toString());
            GameEvent pingEvent = GameEvent.getByKey(new NamespacedKey("test", ping));
            assertNotNull(pingEvent);
            assertEquals(7, pingEvent.getRange());
            assertTrue(org.bukkit.Registry.GAME_EVENT.stream().anyMatch(g -> g == pingEvent));
            assertNull(GameEvent.getByKey(new NamespacedKey("test", "none")));

            CommandProbe.LOG.clear();
            PaperRegistryEditor ed = PaperRegistryEditor.INSTANCE;
            assertTrue(ed.wantsEnchantments());
            EnchantmentDefinition foo = EnchantmentDefinition.builder(org.domi.furnace.api.text.Text.text("Foo")).supportedItems("minecraft:stick").weight(5).maxLevel(3).build();
            EnchantmentDefinition edited = ed.enchantmentAdded("test:foo", foo);
            assertEquals(9, edited.maxLevel());
            assertEquals(List.of("#minecraft:enchantable/sword"), edited.supportedItems());
            assertEquals(foo.exclusiveSet(), edited.exclusiveSet());
            // 거르개: test 가 아닌 키는 두 번째 처리기를 지나쳐 우선순위 -1 처리기만 본다 — 순서는 -1 → 5
            CommandProbe.LOG.clear();
            assertEquals(foo, ed.enchantmentAdded("minecraft:sharpness", foo));
            assertEquals(List.of("add:first:minecraft:sharpness"), CommandProbe.LOG);
            CommandProbe.LOG.clear();
            ed.enchantmentAdded("test:foo", foo);
            assertEquals(List.of("add:first:test:foo", "add:test:foo:3"), CommandProbe.LOG);

            // 고정: 처리기가 만든 항목이 서버로 넘어간다(설정이 빠진 항목은 IllegalStateException 으로 처리기가 받는다)
            CommandProbe.LOG.clear();
            Map<String, EnchantmentDefinition> added = new LinkedHashMap<>();
            ed.enchantmentsFreeze(new RegistryEditor.EnchantmentAdder() {
                @Override public void add(String key, EnchantmentDefinition d) { added.put(key, d); }
                @Override public boolean contains(String key) { return added.containsKey(key); }
            });
            assertEquals(Set.of("test:made"), added.keySet());
            EnchantmentDefinition made = added.get("test:made");
            assertEquals(List.of("#minecraft:enchantable/sword"), made.supportedItems());
            assertEquals(3, made.weight());
            assertEquals(2, made.maxLevel());
            assertEquals(4, made.anvilCost());
            assertEquals(List.of("mainhand"), made.slots());
            assertTrue(CommandProbe.LOG.contains("freeze:bad:supportedItems has not been configured"), CommandProbe.LOG.toString());
            assertTrue(CommandProbe.LOG.contains("freeze:done"), CommandProbe.LOG.toString());
            assertEquals("Made", org.domi.furnace.api.text.serializer.PlainTextSerializer.plain().serialize(made.description()));
        }
    }
}
