package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.TimeUnit;
import net.minecraft.world.level.GameRules;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper 1.21.1 처럼 플러그인이 만든 월드의 게임 규칙·시간·날씨·시작점은 그 월드만의 것이다(Bukkit·NMS 양쪽 길). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitPerWorldStateTest {

    FurnaceTestServer server;
    World main;
    World extra;
    TestPlayer home;
    TestPlayer away;

    @BeforeAll
    void start() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).multiWorld(true).exposeCompatToNative(true).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        home = server.join("Home");
        away = server.join("Away");
        server.tick(3);
        main = Compat.world(server.overworld());
        extra = new WorldCreator("Calm").seed(7L).type(org.bukkit.WorldType.FLAT).createWorld();
        var moved = away.player().teleport(new org.domi.furnace.api.world.Location(handle(extra).dimension(), 0.5, -60, 0.5, 0f, 0f));
        for (int i = 0; i < 600 && !moved.isDone(); i++) { server.tick(1); Thread.sleep(5); }
        assertTrue(moved.get(1, TimeUnit.SECONDS));
        server.tick(3);
    }

    @AfterAll
    void stop() { server.close(); }

    private static org.domi.furnace.api.world.World handle(World w) { return ((CraftWorld) w).furnaceHandle(); }

    private void settle() {
        server.tick(2);
        home.flushReceived();
        away.flushReceived();
    }

    @Test
    void gameRulesStayInTheirWorld() {
        assertTrue(extra.setGameRule(GameRule.DO_MOB_SPAWNING, false));
        assertFalse(extra.getGameRuleValue(GameRule.DO_MOB_SPAWNING));
        assertTrue(main.getGameRuleValue(GameRule.DO_MOB_SPAWNING), "플러그인 월드에서 꺼도 주 월드는 그대로");
        for (World w : Bukkit.getWorlds()) if (w != extra) assertTrue(w.getGameRuleValue(GameRule.DO_MOB_SPAWNING), w.getName());

        assertTrue(main.setGameRule(GameRule.RANDOM_TICK_SPEED, 9));
        assertEquals(3, extra.getGameRuleValue(GameRule.RANDOM_TICK_SPEED));
        extra.setKeepSpawnInMemory(false);
        assertFalse(extra.getKeepSpawnInMemory());
        assertTrue(main.getKeepSpawnInMemory());
        main.setGameRule(GameRule.RANDOM_TICK_SPEED, 3);
    }

    @Test
    void timeAndWeatherReachOnlyThatWorldsPlayers() {
        main.setFullTime(1000);
        main.setStorm(false);
        settle();
        home.clearReceived();
        away.clearReceived();

        extra.setFullTime(18000);
        extra.setStorm(true);
        server.tick(30);   // 비 세기가 0.2 를 넘어야 "비 시작"이 나간다(바닐라 isRaining)
        settle();
        assertTrue(Math.abs(extra.getFullTime() - 18000) < 200, "" + extra.getFullTime());
        assertTrue(Math.abs(main.getFullTime() - 1000) < 200, "" + main.getFullTime());
        assertTrue(extra.hasStorm());
        assertFalse(main.hasStorm());
        assertTrue(away.received(PacketTypes.Clientbound.SET_TIME).stream().anyMatch(p -> Math.abs(p.dayTime()) >= 18000), "그 월드 사람은 새 시간을 받는다");
        assertTrue(home.received(PacketTypes.Clientbound.SET_TIME).stream().allMatch(p -> Math.abs(p.dayTime()) < 2000), "다른 월드 사람에게는 안 간다");
        assertTrue(away.received(PacketTypes.Clientbound.GAME_EVENT).stream().anyMatch(p -> p.event() == 1), "비 시작");
        assertTrue(home.received(PacketTypes.Clientbound.GAME_EVENT).isEmpty(), "주 월드에는 비 소식이 없다");
    }

    @Test
    void spawnLocationIsPerWorld() {
        Location before = main.getSpawnLocation();
        assertTrue(extra.setSpawnLocation(40, -60, -24));
        assertEquals(40, extra.getSpawnLocation().getBlockX());
        assertEquals(-24, extra.getSpawnLocation().getBlockZ());
        assertEquals(before, main.getSpawnLocation());
    }

    @Test
    void nmsViewsSeeTheSameWorld() {
        var level = ((CraftWorld) extra).getHandle();
        var mainLevel = ((CraftWorld) main).getHandle();
        level.getGameRules().getRule(GameRules.RULE_DOFIRETICK).set(false, level);
        assertFalse(extra.getGameRuleValue(GameRule.DO_FIRE_TICK));
        assertTrue(mainLevel.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK));

        long mainTime = main.getFullTime();
        level.setDayTime(30000);
        assertTrue(extra.getFullTime() >= 30000);
        assertTrue(main.getFullTime() < 30000 && main.getFullTime() >= mainTime);
        main.setStorm(false);
        level.setWeatherParameters(0, 6000, true, false);
        assertTrue(extra.hasStorm());
        assertFalse(main.hasStorm());

        // 월드 없는 묶음은 기본값에서 시작해 어느 월드도 바꾸지 않는다
        var loose = new GameRules(net.minecraft.world.flag.FeatureFlags.VANILLA_SET);
        assertFalse(loose.getBoolean(GameRules.RULE_KEEPINVENTORY));
        loose.getRule(GameRules.RULE_KEEPINVENTORY).set(true, null);
        assertTrue(loose.getBoolean(GameRules.RULE_KEEPINVENTORY));
        assertFalse(main.getGameRuleValue(GameRule.KEEP_INVENTORY));
        assertFalse(extra.getGameRuleValue(GameRule.KEEP_INVENTORY));
    }

    @Test
    void worldBorderIsPerWorld() {
        settle();
        home.clearReceived();
        away.clearReceived();
        extra.getWorldBorder().setSize(300);
        extra.getWorldBorder().setCenter(8, -8);
        settle();
        assertEquals(300, extra.getWorldBorder().getSize());
        assertEquals(300, ((CraftWorld) extra).getHandle().getWorldBorder().getSize());
        assertTrue(main.getWorldBorder().getSize() > 1000);
        assertFalse(away.received(PacketTypes.Clientbound.SET_BORDER_SIZE).isEmpty());
        assertTrue(home.received(PacketTypes.Clientbound.SET_BORDER_SIZE).isEmpty(), "다른 월드 사람에게는 안 간다");

        away.clearReceived();
        main.getWorldBorder().setSize(4000);
        settle();
        assertTrue(away.received(PacketTypes.Clientbound.SET_BORDER_SIZE).isEmpty());
        assertFalse(home.received(PacketTypes.Clientbound.SET_BORDER_SIZE).isEmpty());
        assertEquals(300, extra.getWorldBorder().getSize());
    }

    /** Paper: keepSpawnLoaded(FALSE) 로 만든 월드는 spawnChunkRadius 0 으로 시작한다. */
    @Test
    void creatorKeepSpawnLoadedFalse() {
        World w = new WorldCreator("Loose").seed(1L).type(org.bukkit.WorldType.FLAT)
                .keepSpawnLoaded(net.kyori.adventure.util.TriState.FALSE).createWorld();
        assertEquals(0, w.getGameRuleValue(GameRule.SPAWN_CHUNK_RADIUS));
        assertTrue(main.getKeepSpawnInMemory());
    }
}
