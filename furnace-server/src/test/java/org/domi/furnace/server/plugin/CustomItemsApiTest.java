// 공개 API 사용자 아이템 종류: 등록·키로 꺼내기, 동작 잇기, 아이템 인자(/give)·조건 인자(/clear)·제안·명령 트리, 같은 키의 사용자 블록.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.item.ItemBehavior;
import org.domi.furnace.api.item.ItemUseContext;
import org.domi.furnace.api.item.ItemUseResult;
import org.domi.furnace.api.item.custom.CustomItemSpec;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.custom.CustomBlockBehavior;
import org.domi.furnace.api.world.custom.CustomBlockSpec;
import org.domi.furnace.server.ConcurrentEmbeddedChannel;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestPluginContexts;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ItemBehaviorHooks;
import org.domi.furnace.server.command.arguments.ItemArgument;
import org.domi.furnace.server.command.arguments.ItemPredicateArgument;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.command.brigadier.Suggestion;
import org.domi.furnace.server.command.brigadier.SuggestionsBuilder;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.item.CustomItemLookup;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CustomItemsApiTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private final TestPlugins.Gamma a = new TestPlugins.Gamma();
    private final TestPlugins.Gamma b = new TestPlugins.Gamma();

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @BeforeEach
    void setUp() throws Exception {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp, sched);
        host = core.plugins();
        core.world().setRegistries(org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt"),
                org.domi.furnace.server.world.ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"));
        TestPluginContexts.init(a, host, "items-a", tmp);
        TestPluginContexts.init(b, host, "items-b", tmp);
        core.world().submitAtChunk(C00, r -> r.chunkAtBlocking(C00)).get(30, TimeUnit.SECONDS);
    }

    @AfterEach
    void tearDown() throws Exception {
        host.customItems().removeAll(a);
        host.customBlocks().removeAll(a);
        host.itemBehaviors().removeAll(a);
        host.itemBehaviors().removeAll(b);
        host.close();
        sched.close();
        TestServers.drainIoPools();
    }

    private Player player(PlayerInventory inv) {
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new ConcurrentEmbeddedChannel());
        p.inventory(inv);
        p.inventoryHost(new Player.InventoryHost() {
            public ItemStack slot(int w) { return inv.get(w); }
            public int selected() { return 0; }
            public void replace(int w, ItemStack expect, ItemStack now) { inv.replace(w, expect, now); }
            public int permissionLevel() { return 0; }
        });
        p.applyMove(8.5, -60, 8.5, 0, 0, true);
        return p;
    }

    private <T> T at(java.util.function.Function<org.domi.furnace.server.world.Region, T> f) throws Exception {
        return core.world().submitAtChunk(C00, f::apply).get(30, TimeUnit.SECONDS);
    }

    private static ItemArgument.ItemInput parse(String s) throws CommandSyntaxException { return ItemArgument.item().parse(new StringReader(s)); }

    private static List<String> suggest(String s) {
        return ItemArgument.item().listSuggestions(null, new SuggestionsBuilder(s, 0)).join().getList().stream().map(Suggestion::getText).toList();
    }

    private static CustomItemSpec spec() { return CustomItemSpec.of("stick").name(Text.text("시험")).model(1001).maxStackSize(16); }

    @Test
    void registeredTypeCarriesItsLookAndCanBeFetchedByKey() {
        var api = host.customItems();
        var t = api.register(a, "test:testitem", spec());
        assertEquals("test:testitem", t.key());
        var s = t.stack(3);
        assertEquals("minecraft:stick", s.type());
        assertEquals(3, s.amount());
        assertEquals(org.domi.furnace.api.item.CustomModelData.of(1001), s.get(org.domi.furnace.api.item.ItemComponents.CUSTOM_MODEL_DATA));
        assertEquals(16, s.get(org.domi.furnace.api.item.ItemComponents.MAX_STACK_SIZE));
        assertSame(t, api.typeOf(s).orElseThrow());
        assertTrue(t.is(s));
        assertFalse(t.is(org.domi.furnace.api.item.ItemStack.of("stick")));
        assertEquals(t.stack(), api.stack("test:testitem").orElseThrow());
        assertTrue(api.stack("test:none").isEmpty());

        String own = api.register(a, "plain", CustomItemSpec.of("paper")).key();
        assertEquals(a.description().namespace() + ":plain", own, "이름만 주면 플러그인 이름공간");
        assertThrows(IllegalArgumentException.class, () -> api.register(b, "test:testitem", spec()), "이미 있는 키");
        assertThrows(IllegalArgumentException.class, () -> api.register(a, "minecraft:thing", spec()));
        assertThrows(IllegalArgumentException.class, () -> api.register(a, "Bad Name", spec()));
        assertThrows(IllegalArgumentException.class, () -> api.register(a, "nobase", CustomItemSpec.of("no_such_item")));
        assertThrows(IllegalArgumentException.class, () -> api.register(a, "sword", CustomItemSpec.of("diamond_sword").maxStackSize(5)), "내구도와 겹치기");
        assertFalse(api.unregister(b, "test:testitem"), "남의 것은 못 지운다");
        assertTrue(api.unregister(a, "test:testitem"));
        assertTrue(api.typeOf(s).isEmpty());
    }

    @Test
    void behaviourRunsForTheTypeAndLeavesWithThePlugin() throws Exception {
        List<String> seen = new ArrayList<>();
        var t = host.customItems().register(a, "wand", spec(), new ItemBehavior() {
            @Override public ItemUseResult use(ItemUseContext ctx) {
                seen.add(host.customItems().typeOf(ctx.stack()).orElseThrow().key());
                return ItemUseResult.CONSUME;
            }
        });
        PlayerInventory inv = new PlayerInventory();
        inv.set(36, ApiConvert.item(t.stack(), core.world().itemRegistry()));
        Player p = player(inv);
        at(r -> {
            r.adopt(p);
            r.handleUseItem(p, 0, 1, 0f, 0f);
            return null;
        });
        assertEquals(List.of(t.key()), seen);
        assertNotNull(ItemBehaviorHooks.get());
        host.customItems().removeAll(a);
        assertNull(ItemBehaviorHooks.get(), "등록이 없으면 입구가 비어 바닐라만 돈다");
        assertNull(CustomItemLookup.get());
        assertThrows(CommandSyntaxException.class, () -> parse(t.key()));
    }

    @Test
    void giveArgumentFindsTheKeyAndKeepsItUnderExtraComponents() throws Exception {
        assertThrows(CommandSyntaxException.class, () -> parse("test:testitem"));
        var t = host.customItems().register(a, "test:testitem", spec().maxStackSize(64));
        var items = core.world().itemRegistry();
        ItemStack given = parse("test:testitem").createItemStack(5, true);
        assertEquals(t.stack(5), ApiConvert.item(given, items), "API 로 꺼낸 것과 같아 한 칸에 겹친다");
        ItemStack api = ApiConvert.item(t.stack(5), items);
        assertEquals(api, given);

        ItemStack extra = parse("test:testitem[custom_data={mine:1},max_stack_size=2]").createItemStack(1, true);
        assertEquals("test:testitem", CustomItemLookup.keyOf(extra), "custom_data 를 바꿔도 키는 남는다");
        assertEquals(2, ItemArgument.maxStackSize(extra));
        assertEquals("minecraft:stick", ItemTools.itemName(extra));
        assertThrows(CommandSyntaxException.class, () -> parse("test:nope"));

        var only = ItemPredicateArgument.itemPredicate().parse(new StringReader("test:testitem"));
        assertTrue(only.test(given));
        assertFalse(only.test(B.stack("minecraft:stick", 1)));
    }

    @Test
    void suggestionsFollowVanillaAndIncludeCustomKeys() {
        assertEquals(List.of("minecraft:diamond_sword"), suggest("diamond_sw"));
        assertEquals(List.of("["), suggest("stick"));
        assertEquals(List.of("minecraft:max_damage=", "minecraft:max_stack_size="), suggest("stick[max").stream().filter(x -> !x.equals("!")).toList());
        assertEquals(List.of("="), suggest("stick[max_damage"));
        assertEquals(List.of(",", "]"), suggest("stick[max_damage=3"));
        assertEquals(List.of(), suggest("test:te"));
        host.customItems().register(a, "test:testitem", spec());
        assertEquals(List.of("test:testitem"), suggest("test:te"));
        assertEquals(List.of("minecraft:test_block", "minecraft:test_instance_block", "test:testitem"), suggest("test"));
    }

    /** 아이템 인자 노드의 제안 공급자: 등록이 없으면 비워 클라이언트가 스스로 제안하고, 있으면 서버에 묻는다. */
    @Test
    void clientTreeAsksTheServerOnlyWhileItemsExist() {
        var root = new org.domi.furnace.server.command.brigadier.RootCommandNode<org.domi.furnace.server.command.CommandSource>();
        root.addChild(org.domi.furnace.server.command.Commands.argument("item", ItemArgument.item()).build());
        java.util.function.Supplier<String> provider = () -> org.domi.furnace.server.command.CommandTreePacket.toClient(root, null, true)
                .children().iterator().next().suggestionProvider();
        assertNull(provider.get());
        host.customItems().register(a, "test:testitem", spec());
        assertEquals("minecraft:ask_server", provider.get());
    }

    @Test
    void customBlockSharesTheKey() throws Exception {
        var note = BlockData.parse("minecraft:note_block[instrument=banjo,note=3,powered=false]");
        var ore = host.customItems().register(a, "ore", spec());
        host.customBlocks().register(a, "ore", CustomBlockSpec.of(note).item(ore.stack()), new CustomBlockBehavior() {});
        assertEquals(ore.stack(), host.customBlocks().type(ore.key()).orElseThrow().item(), "블록의 아이템과 아이템 종류가 같은 스택");
        assertThrows(IllegalArgumentException.class, () -> {
            host.customItems().register(a, "gem", spec());
            host.customBlocks().register(a, "gem", CustomBlockSpec.of(note).item(org.domi.furnace.api.item.ItemStack.of("paper")), new CustomBlockBehavior() {});
        }, "같은 키에 다른 아이템");

        host.customBlocks().register(a, "slab", CustomBlockSpec.of(note).item(org.domi.furnace.api.item.ItemStack.of("paper")), new CustomBlockBehavior() {});
        String slab = a.description().namespace() + ":slab";
        assertEquals(slab, CustomItemLookup.keyOf(parse(slab).createItemStack(1, true)), "아이템 종류가 없어도 블록의 아이템을 /give 로 받는다");
        assertThrows(IllegalArgumentException.class, () -> host.customItems().register(a, "slab", spec()));
        host.customItems().removeAll(a);
        assertNotNull(CustomItemLookup.get(), "블록 아이템이 남아 있다");
        host.customBlocks().removeAll(a);
        assertNull(CustomItemLookup.get());
    }
}
