// 이식 장부가 찾은 빠진 바닐라 동작(L-01 거북 등딱지·L-03 죽은 플레이어 용서·L-04 지식의 책)과 그때의 Paper 이벤트.
package org.domi.furnace.server.plugin;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.event.entity.EntityPotionEffectEvent;
import org.domi.furnace.api.event.player.PlayerRecipeDiscoverEvent;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.effect.MobEffect;
import org.domi.furnace.server.effect.MobEffectInstance;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.entity.PlayerVitals;
import org.domi.furnace.server.entity.Wolf;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.ChunkPos;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.Region;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LedgerGapBehaviorsTest {

    private static final ChunkPos C00 = new ChunkPos(0, 0);
    private static final int HEAD = 5;
    private static final Path VANILLA = Path.of("../tools/vanilla-data/server-" + GameVersion.MINECRAFT);

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private PluginHost host;
    private DataPackManager packs;
    private final TestPlugins.Gamma plugin = new TestPlugins.Gamma();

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
        core.gameRules().set("doMobSpawning", 0);
        plugin.setEnabled(true);
    }

    @AfterEach
    void tearDown() throws Exception {
        host.eventsImpl().unregisterAll(plugin);
        host.close();
        sched.close();
        if (packs != null) packs.close();
        TestServers.drainIoPools();
    }

    private <T> T at(java.util.function.Function<Region, T> f) throws Exception {
        return core.world().submitAtChunk(C00, f).get(30, TimeUnit.SECONDS);
    }

    private Player player() {
        Player p = new Player(core.world().entityIds().next(), UUID.randomUUID(), "A", new EmbeddedChannel());
        PlayerInventory inv = new PlayerInventory();
        p.inventory(inv);
        p.inventoryHost(new Player.InventoryHost() {
            public ItemStack slot(int w) { return inv.get(w); }
            public int selected() { return 0; }
            public void replace(int w, ItemStack expect, ItemStack now) { inv.replace(w, expect, now); }
            public int permissionLevel() { return 0; }
        });
        p.vitals().env(core.vitalsEnv());
        p.applyMove(8, -60, 8, 0, 0, true);
        return p;
    }

    private static ItemStack item(String name, int count) {
        return new ItemStack(ItemContext.id("minecraft:item", name), count);
    }

    private static PlayerVitals.Surroundings head(boolean eyeInWater) {
        return new PlayerVitals.Surroundings(true, eyeInWater, eyeInWater, false, null, false, -64);
    }

    @Test
    void turtleHelmetGivesWaterBreathingWhileEyesAreDry() {
        List<String> events = new CopyOnWriteArrayList<>();
        host.eventsImpl().subscribe(plugin, EntityPotionEffectEvent.class, e -> events.add(e.cause() + ":" + e.action()));
        Player p = player();
        PlayerVitals v = p.vitals();
        v.tick(head(false));
        assertNull(v.getEffect(MobEffect.WATER_BREATHING), "안 쓰면 없다");
        p.inventory().set(HEAD, item("turtle_helmet", 1));
        v.tick(head(true));
        assertNull(v.getEffect(MobEffect.WATER_BREATHING), "눈이 물속이면 새로 걸지 않는다");
        v.tick(head(false));
        MobEffectInstance e = v.getEffect(MobEffect.WATER_BREATHING);
        assertNotNull(e);
        assertEquals(200, e.duration());
        assertEquals(0, e.amplifier());
        assertFalse(e.ambient());
        assertFalse(e.visible());
        assertTrue(e.showIcon());
        assertEquals("TURTLE_HELMET:ADDED", events.get(0));
        for (int i = 0; i < 5; i++) v.tick(head(true));
        assertEquals(195, v.getEffect(MobEffect.WATER_BREATHING).duration(), "물속에서는 줄어들기만 한다");
        v.tick(head(false));
        assertEquals(200, v.getEffect(MobEffect.WATER_BREATHING).duration());
    }

    /** 플레이어에게 화난 늑대를 두고 플레이어를 죽인 뒤 늑대의 화낼 상대를 본다. */
    private UUID angerAfterDeath(double wolfX) throws Exception {
        Player p = player();
        Wolf wolf = at(r -> {
            var level = r.level();
            Wolf w = new Wolf(level, level.nextEntityId());
            w.moveTo(wolfX, -60, 8.5, 0, 0);
            level.addFreshEntity(w);
            w.setPersistentAngerTarget(p.uuid());
            w.setRemainingPersistentAngerTime(400);
            p.vitals().env(core.vitalsEnv());
            p.currentLevel = level;
            p.vitals().hurt(DamageType.byKey("generic_kill"), 1000.0F);
            return w;
        });
        return at(r -> wolf.getPersistentAngerTarget());
    }

    @Test
    void neutralMobsForgiveDeadPlayer() throws Exception {
        assertNull(angerAfterDeath(12.5));
    }

    @Test
    void forgivenessFollowsGameRuleAndRange() throws Exception {
        assertNotNull(angerAfterDeath(12.5 + 40), "가로 32칸 밖은 그대로");
        core.gameRules().set("forgiveDeadPlayers", 0);
        assertNotNull(angerAfterDeath(12.5), "규칙이 꺼지면 그대로");
    }

    /** 제작법 표가 필요한 시험만 바닐라 데이터 팩을 싣는다(로컬에 데이터가 없으면 건너뛴다). */
    private void loadRecipes() {
        Assumptions.assumeTrue(Files.isDirectory(VANILLA.resolve("data/minecraft/recipes")), "로컬 바닐라 데이터 없음");
        packs = DataPackManager.start(VANILLA, tmp, org.domi.furnace.server.world.storage.LevelData.create("world", 1L, true,
                false, GameMode.SURVIVAL, false, org.domi.furnace.server.world.Difficulty.EASY, List.of("vanilla"), List.of()),
                RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
        core.dataPacks(packs);
    }

    private Player reader(ItemStack book) throws Exception {
        loadRecipes();
        Player p = player();
        p.inventory().set(36, book);
        at(r -> { r.adopt(p); p.currentLevel = r.level(); p.ownerRegion = r; return null; });
        return p;
    }

    private static ItemStack book(String... recipes) {
        return org.domi.furnace.server.item.TagItems.with(item("knowledge_book", 1), "{Recipes:['" + String.join("','", recipes) + "']}");
    }

    private ItemStack use(Player p) throws Exception {
        at(r -> { r.handleUseItem(p, 0, 1, p.yaw(), p.pitch()); return null; });
        return p.inventory().get(36);
    }

    private static boolean knows(Player p, String recipe) {
        return p.recipeBook().contains(ResourceId.parse(recipe));
    }

    @Test
    void knowledgeBookUnlocksRecipesAndIsConsumed() throws Exception {
        List<String> found = new CopyOnWriteArrayList<>();
        host.eventsImpl().subscribe(plugin, PlayerRecipeDiscoverEvent.class, e -> found.add(e.recipe().toString()));
        Player p = reader(book("minecraft:stick", "minecraft:ladder"));
        assertTrue(use(p).isEmpty());
        assertTrue(knows(p, "minecraft:stick"));
        assertTrue(knows(p, "minecraft:ladder"));
        assertEquals(2, found.size());
    }

    @Test
    void knowledgeBookWithUnknownRecipeIsConsumedWithoutUnlocking() throws Exception {
        Player p = reader(book("minecraft:stick", "minecraft:no_such_recipe"));
        assertTrue(use(p).isEmpty(), "바닐라는 검사 전에 책을 줄인다");
        assertFalse(knows(p, "minecraft:stick"));
    }

    @Test
    void knowledgeBookStaysInCreative() throws Exception {
        Player p = reader(book("minecraft:stick"));
        p.vitals().setGameMode(GameMode.CREATIVE);
        assertFalse(use(p).isEmpty());
        assertTrue(knows(p, "minecraft:stick"));
    }
}
