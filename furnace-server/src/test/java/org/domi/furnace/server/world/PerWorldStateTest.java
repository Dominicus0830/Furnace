package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.api.world.GameRule;
import org.domi.furnace.api.world.WorldCreator;
import org.domi.furnace.api.world.WorldGenerator;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.TestServers;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.config.Config;
import org.domi.furnace.server.net.ChunkWorkerPool;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.sched.FurnaceSchedulerImpl;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.domi.furnace.server.world.storage.LevelData;
import org.domi.furnace.server.world.storage.LevelStorage;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/**
 * 월드마다의 게임 규칙·시간·날씨·스폰. 추가 월드는 Paper 처럼 자기 level.dat 로 돌고, 기본 세 차원은 플러그인이 한 월드만 바꾸기 전까지
 * 바닐라처럼 하나를 함께 쓴다.
 */
class PerWorldStateTest {

    private static final GameRule<Boolean> KEEP = GameRule.bool("keepInventory");
    private static final GameRule<Boolean> MOBS = GameRule.bool("doMobSpawning");
    private static final GameRule<Boolean> DAYLIGHT = GameRule.bool("doDaylightCycle");

    @TempDir Path tmp;
    private FurnaceSchedulerImpl sched;
    private ServerCore core;
    private WorldManager manager;
    private World nether;

    @BeforeEach
    void setUp() { start(LevelData.create("world", 1234L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of("vanilla"), List.of())); }

    private void start(LevelData level) {
        sched = new FurnaceSchedulerImpl(50_000_000L, 1);
        core = TestServers.core(tmp.resolve("world"), sched, reg -> new SuperflatWorldSource(reg, 0), level);
        var dims = new Dimensions();
        dims.register(core.world());
        var reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        var registries = RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt");
        var io = TestServers.ioPool();
        manager = new WorldManager(new WorldManager.Parts(tmp, reg, ItemRegistry.load("items/" + GameVersion.RESOURCE_TAG + ".txt"), registries,
                registries.indexOf("minecraft:worldgen/biome", "minecraft:plains"), 7, new ChunkWorkerPool(1), sched, null,
                Config.DEFAULT, false, io, io), dims, core.levelData(), "world");
        nether = manager.build(DimensionType.NETHER, tmp.resolve("world"), new SuperflatWorldSource(reg, 0)).world();
        nether.defaultSpawn(core.world().defaultSpawn());
        dims.register(nether);
        core.dimensions(dims);
        core.worldManager(manager);
    }

    @AfterEach
    void tearDown() {
        manager.closeAllForShutdown();
        sched.close();
    }

    /** 서버를 껐다 켠다(level.dat 왕복). */
    private void restart() {
        core.writeLevelData();
        LevelData saved = LevelData.fromNbt(core.levelData().toNbt(0L));
        tearDown();
        start(saved);
    }

    private org.domi.furnace.api.world.World handle(World w) { return core.plugins().world(w.dimension()); }

    private World create(String name) throws Exception {
        core.plugins().createWorld(WorldCreator.named(name).generator(WorldGenerator.VOID).build()).get(60, TimeUnit.SECONDS);
        return core.world("minecraft:" + name);
    }

    private World reload(World w) throws Exception {
        String name = w.levelName();
        assertTrue(manager.unload(w, true).get(60, TimeUnit.SECONDS));
        return manager.load(name).get(60, TimeUnit.SECONDS);
    }

    private void run(String command) { core.commands().performPrefixedCommandAsync(CommandSource.console(core), command).join(); }

    /** 추가 월드의 level.dat 을 고쳐 쓴다(월드를 내린 동안). */
    private void editLevelDat(String name, Consumer<LevelData> edit, boolean dropMarker) throws Exception {
        LevelStorage s = LevelStorage.open(tmp.resolve(name));
        try {
            LevelData d = s.loadLevelData();
            edit.accept(d);
            if (dropMarker) {   // 옛 Furnace 파일: 표시 없음
                var nbt = d.toNbt(0L);
                nbt.tags().remove(LevelData.FURNACE_OWN_STATE);
                d = LevelData.fromNbt(nbt);
            }
            s.saveLevelData(d);
        } finally {
            s.close();
        }
    }

    @Test
    void newExtraWorldStartsFreshLikePaper() throws Exception {
        core.gameRules().set("keepInventory", 1);
        core.clock().restore(5000, 7000, 0, 100, 100, true, true);
        World w = create("fresh");
        assertEquals(new GameRules().toStrings(), w.gameRules().toStrings(), "Paper CraftServer.createWorld: 기본 규칙");
        assertEquals(0, w.gameTime());
        assertEquals(0, w.dayTime());
        assertFalse(handle(w).weather().raining());
        assertFalse(w.levelServices().isRaining());
        assertTrue(core.world().levelServices().isRaining());
        assertTrue(handle(w).ownsClock());
    }

    @Test
    void changesStayInTheExtraWorldAndSurviveReload() throws Exception {
        World w = create("own");
        var h = handle(w);
        h.setGameRule(MOBS, false);
        assertTrue(h.setDayTime(13_000));
        assertTrue(h.setWeather(true, true, 700, 800, 0));
        assertTrue(h.setSpawnLocation(1, 2, 3, 4f));

        assertFalse(w.levelServices().gameRule("doMobSpawning"), "몹 스폰이 보는 값");
        assertTrue(core.world().levelServices().gameRule("doMobSpawning"), "다른 월드는 그대로");
        assertTrue(nether.levelServices().gameRule("doMobSpawning"));
        assertEquals(0, core.world().dayTime());
        assertEquals(0, nether.dayTime());
        assertFalse(core.clock().rainingFlag());
        assertArrayEquals(new int[] {1, 2, 3}, w.levelServices().sharedSpawnPos());

        w = reload(w);
        assertFalse(w.gameRules().getBoolean("doMobSpawning"));
        assertTrue(w.gameRules().getBoolean("doMobLoot"));
        assertEquals(13_000, w.dayTime());
        var weather = handle(w).weather();
        assertTrue(weather.raining() && weather.thundering());
        assertEquals(700, weather.rainTime());
        assertEquals(800, weather.thunderTime());
        assertEquals(new SpawnPoint(1, 2, 3, 4f), w.defaultSpawn());
    }

    @Test
    void mainWorldChangesDoNotReachExtraWorlds() throws Exception {
        World w = create("calm");
        run("gamerule keepInventory true");
        run("time set 6000");
        run("weather thunder");
        run("setworldspawn 9 70 9");
        assertFalse(w.gameRules().getBoolean("keepInventory"));
        assertEquals(0, w.dayTime());
        assertFalse(w.clock().rainingFlag());
        assertNotEquals(9, w.defaultSpawn().x());
        assertTrue(nether.gameRules().getBoolean("keepInventory"), "네더는 바닐라처럼 함께 쓴다");
        assertEquals(6000, nether.dayTime());
    }

    @Test
    void commandsActOnTheWorldTheyRunIn() throws Exception {
        World w = create("cmd");
        run("execute in minecraft:cmd run gamerule keepInventory true");
        run("execute in minecraft:cmd run time set 6000");
        run("execute in minecraft:cmd run time add 500");
        run("execute in minecraft:cmd run weather rain 40s");
        run("execute in minecraft:cmd run setworldspawn 9 70 9");
        assertTrue(w.gameRules().getBoolean("keepInventory"));
        assertEquals(6500, w.dayTime());
        assertTrue(w.clock().rainingFlag());
        assertEquals(800, w.clock().rainTime());
        assertEquals(9, w.defaultSpawn().x());
        assertFalse(core.gameRules().getBoolean("keepInventory"));
        assertEquals(0, core.world().dayTime());
        assertFalse(core.clock().rainingFlag());
        assertNotEquals(9, core.world().defaultSpawn().x());
    }

    @Test
    void eachWorldTicksItsOwnClock() throws Exception {
        World w = create("frozen");
        handle(w).setGameRule(DAYLIGHT, false);
        core.world().clock().setDayTime(100);
        for (int i = 0; i < 5; i++) core.tick();
        assertEquals(105, core.world().dayTime());
        assertEquals(105, nether.dayTime());
        assertEquals(0, w.dayTime(), "그 월드의 doDaylightCycle");
        assertEquals(5, w.gameTime(), "월드 틱은 흐른다");
        handle(w).setDayTime(18_000);
        core.tick();
        assertTrue(w.getSkyDarken() > 4, "그 월드 시각의 하늘 밝기: " + w.getSkyDarken());
        assertEquals(0, core.world().getSkyDarken());
    }

    @Test
    void worldsSavedWhenTheServerHadOneRuleSetKeepWhatTheyEffectivelyHad() throws Exception {
        World w = create("old");
        assertTrue(manager.unload(w, true).get(60, TimeUnit.SECONDS));
        editLevelDat("old", d -> { d.gameTime = 1111; d.dayTime = 2222; }, true);
        core.gameRules().set("keepInventory", 1);
        core.gameRules().set("randomTickSpeed", 7);
        core.clock().restore(9, 9, 0, 300, 400, true, false);

        w = manager.load("old").get(60, TimeUnit.SECONDS);
        assertTrue(w.gameRules().getBoolean("keepInventory"), "그때 실제로 쓰던 주 월드 규칙");
        assertEquals(7, w.gameRules().getInt("randomTickSpeed"));
        assertEquals(1111, w.gameTime(), "시각은 파일에 저장돼 있었다");
        assertEquals(2222, w.dayTime());
        assertTrue(w.clock().rainingFlag());

        core.gameRules().set("keepInventory", 0);
        w = reload(w);
        assertTrue(w.gameRules().getBoolean("keepInventory"), "한 번 옮긴 뒤로는 자기 값");
    }

    @Test
    void rulesInAFileFromPaperAreNotReplaced() throws Exception {
        World w = create("paper");
        assertTrue(manager.unload(w, true).get(60, TimeUnit.SECONDS));
        editLevelDat("paper", d -> d.gameRules.put("doMobSpawning", "false"), true);
        core.gameRules().set("keepInventory", 1);
        w = manager.load("paper").get(60, TimeUnit.SECONDS);
        assertFalse(w.gameRules().getBoolean("doMobSpawning"));
        assertFalse(w.gameRules().getBoolean("keepInventory"), "파일에 적힌 규칙 그대로");
    }

    /** 플러그인이 월드를 따로 만지지 않으면 바닐라: 규칙·시계가 하나고 level.dat 에 새 칸도 없다. */
    @Test
    void baseDimensionsShareEverythingUntilAPluginChangesOne() {
        run("execute in minecraft:the_nether run gamerule keepInventory true");
        run("execute in minecraft:the_nether run time set 4000");
        run("execute in minecraft:the_nether run weather rain");
        assertTrue(core.gameRules().getBoolean("keepInventory"));
        assertEquals(4000, core.world().dayTime());
        assertTrue(core.clock().rainingFlag());
        assertSame(core.clock(), nether.clock());
        assertFalse(handle(nether).ownsClock());
        core.writeLevelData();
        assertFalse(core.levelData().toNbt(0L).contains(LevelData.DIMENSION_STATE));
        int x = core.world().defaultSpawn().x();
        run("execute in minecraft:the_nether run setworldspawn 77 70 77");
        assertNotEquals(x, 77);
        assertEquals(77, core.world().defaultSpawn().x(), "1.21.9: 어느 차원에서든 월드 스폰을 옮긴다");
        assertEquals("minecraft:the_nether", core.levelData().spawnDimension);
        assertEquals(77, nether.defaultSpawn().x());
        restart();
        assertTrue(nether.gameRules().getBoolean("keepInventory"));
        assertSame(core.clock(), nether.clock());
    }

    @Test
    void pluginChangeToTheNetherStaysThereAndIsSaved() {
        core.world().clock().setDayTime(500);
        var h = handle(nether);
        h.setGameRule(KEEP, true);
        assertTrue(h.setDayTime(9000));
        assertTrue(h.setSpawnLocation(5, 6, 7, 0f));
        assertFalse(core.gameRules().getBoolean("keepInventory"));
        assertEquals(500, core.world().dayTime());
        core.tick();
        assertEquals(9001, nether.dayTime());
        assertEquals(501, core.world().dayTime());
        core.setWorldSpawn(20, 70, 20, 0f);
        assertEquals(5, nether.defaultSpawn().x());

        restart();
        assertTrue(nether.gameRules().getBoolean("keepInventory"));
        assertFalse(core.gameRules().getBoolean("keepInventory"));
        assertEquals(9001, nether.dayTime());
        assertEquals(501, core.world().dayTime());
        assertEquals(1, nether.gameTime());
        assertEquals(5, nether.defaultSpawn().x());
        run("gamerule doMobSpawning false");
        assertFalse(nether.gameRules().getBoolean("doMobSpawning"), "갈라지지 않은 규칙은 계속 함께 쓴다");
    }

    @Test
    void pluginChangeToTheOverworldDoesNotReachTheNether() {
        var h = handle(core.world());
        h.setGameRule(KEEP, true);
        h.setDayTime(3000);
        h.setWeather(true, null, 500, null, 0);
        assertFalse(nether.gameRules().getBoolean("keepInventory"));
        assertEquals(0, nether.dayTime());
        assertFalse(handle(nether).weather().raining());
        assertTrue(core.clock().rainingFlag());
    }

    @Test
    void stoppingTheSunInOneBaseDimensionSplitsTheirClocks() {
        handle(core.world()).setGameRule(DAYLIGHT, false);
        core.tick();
        core.tick();
        assertEquals(0, core.world().dayTime());
        assertEquals(2, nether.dayTime(), "네더는 옛 규칙대로 계속 흐른다");
        assertEquals(2, nether.gameTime());
    }

    @Test
    void serverWideRegistryChangesEveryWorld() throws Exception {
        World w = create("all");
        handle(nether).setGameRule(MOBS, false);
        org.domi.furnace.api.world.GameRuleRegistry everywhere = core.plugins().gameRules();
        everywhere.set(KEEP, true);
        everywhere.set(MOBS, false);
        for (World o : core.worlds()) {
            assertTrue(o.gameRules().getBoolean("keepInventory"), o.dimension());
            assertFalse(o.gameRules().getBoolean("doMobSpawning"), o.dimension());
        }
        assertTrue(nether.gameRules().separated().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> handle(w).setGameRule(GameRule.bool("nope"), true));
        assertThrows(IllegalArgumentException.class, () -> handle(w).gameRule(GameRule.integer("keepInventory")));
    }

    // ------------------------------------------------------------------ 월드 보더

    @Test
    void extraWorldKeepsItsOwnBorder() throws Exception {
        core.border().setSize(5000);
        World w = create("bordered");
        assertEquals(WorldBorder.MAX_SIZE, w.border().getSize(), "Paper: 새 월드는 기본 보더");
        assertEquals(WorldBorder.MAX_SIZE, nether.border().getSize(), "1.21.9: 차원마다 보더가 따로");

        run("execute in minecraft:bordered run worldborder set 200");
        run("execute in minecraft:bordered run worldborder center 100.0 -40.0");
        run("execute in minecraft:bordered run worldborder damage buffer 1");
        assertEquals(200, w.border().getSize());
        assertEquals(5000, core.border().getSize());
        assertEquals(WorldBorder.MAX_SIZE, nether.border().getSize());
        assertTrue(w.levelServices().withinBorder(150, 0));
        assertFalse(w.levelServices().withinBorder(-50, 0));
        assertTrue(core.world().levelServices().withinBorder(-50, 0));
        run("execute in minecraft:the_nether run worldborder set 3000");
        assertEquals(3000, nether.border().getSize(), "네더에서 치면 네더 보더");
        assertEquals(5000, core.border().getSize());
        assertEquals(200, w.border().getSize());

        w = reload(w);
        assertEquals(200, w.border().getSize());
        assertEquals(100, w.border().getCenterX());
        assertEquals(-40, w.border().getCenterZ());
        assertEquals(1, w.border().getDamageSafeZone());
    }

    /** 추가 네더의 보더 중심은 그 월드 좌표 그대로이고 패킷에도 그대로 간다(1.21.9 부터 클라이언트가 나누지 않는다). */
    @Test
    void extraNetherBorderCenterIsNotDivided() throws Exception {
        World w = manager.create(WorldCreator.named("hot").environment(org.domi.furnace.api.world.WorldEnvironment.NETHER)
                .generator(WorldGenerator.VOID).build()).get(60, TimeUnit.SECONDS);
        w.border().setCenter(100, -16);
        w.border().setSize(50);
        assertEquals(100, w.border().getCenterX());
        assertEquals(100, org.domi.furnace.server.net.protocol.play.InitializeBorder.of(w.border()).centerX());
        assertEquals(-16, org.domi.furnace.server.net.protocol.play.SetBorderCenter.of(w.border()).centerZ());
        w = reload(w);
        w = reload(w);
        assertEquals(100, w.border().getCenterX(), "저장을 거듭해도 밀리지 않는다");

        core.border().setCenter(800, 0);
        assertEquals(0, nether.border().getCenterX(), "기본 네더도 오버월드를 따르지 않는다");
    }

    @Test
    void worldsThatFollowedTheMainBorderKeepIt() throws Exception {
        World w = create("oldborder");
        World p = create("paperborder");
        assertTrue(manager.unload(w, true).get(60, TimeUnit.SECONDS));
        assertTrue(manager.unload(p, true).get(60, TimeUnit.SECONDS));
        editLevelDat("oldborder", d -> { }, true);
        editLevelDat("paperborder", d -> d.legacyWorldBorder = new WorldBorder.Settings(1, 2, 0.2, 5, 5, 15, 77, 0, 77), true);
        core.border().setCenter(16, 32);
        core.border().setSize(600);
        w = manager.load("oldborder").get(60, TimeUnit.SECONDS);
        assertEquals(600, w.border().getSize(), "그동안 실제로 서 있던 보더");
        assertEquals(16, w.border().getCenterX());
        p = manager.load("paperborder").get(60, TimeUnit.SECONDS);
        assertEquals(77, p.border().getSize(), "Paper 폴더에 적힌 보더는 그대로");

        core.border().setSize(900);
        assertEquals(600, w.border().getSize());
        w = reload(w);
        assertEquals(600, w.border().getSize());
    }
}
