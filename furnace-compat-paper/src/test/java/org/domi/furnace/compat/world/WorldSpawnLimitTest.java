package org.domi.furnace.compat.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.entity.SpawnCategory;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** World 스폰 상한·getHighestBlockAt·getPlayerCount — Paper CraftWorld 와 같은 위임. */
class WorldSpawnLimitTest {

    private static FurnaceTestServer server;

    @BeforeAll
    static void start() {
        server = FurnaceTestServer.builder().start();
        Bukkit.setServer(CraftServer.INSTANCE);
    }

    @AfterAll
    static void stop() { server.close(); }

    @Test
    void spawnLimitRoundTripAndLegacyNames() {
        World w = Bukkit.getWorlds().get(0);
        int vanilla = w.getMonsterSpawnLimit();
        assertEquals(70, vanilla);
        w.setMonsterSpawnLimit(12);
        assertEquals(12, w.getSpawnLimit(SpawnCategory.MONSTER));
        assertEquals(12, ((org.bukkit.craftbukkit.CraftWorld) w).getSpawnLimitUnsafe(SpawnCategory.MONSTER));
        assertEquals(-1, ((org.bukkit.craftbukkit.CraftWorld) w).getSpawnLimitUnsafe(SpawnCategory.MISC));
        w.setAnimalSpawnLimit(3);
        assertEquals(3, w.getAnimalSpawnLimit());
        w.setWaterAnimalSpawnLimit(4);
        assertEquals(4, w.getSpawnLimit(SpawnCategory.WATER_ANIMAL));
        w.setSpawnLimit(SpawnCategory.MONSTER, -1);
        assertEquals(70, w.getMonsterSpawnLimit());
        w.setSpawnLimit(SpawnCategory.ANIMAL, -1);
        w.setSpawnLimit(SpawnCategory.MONSTER, 50_000);
        assertEquals(50_000, w.getMonsterSpawnLimit());
        w.setSpawnLimit(SpawnCategory.MONSTER, -1);
        w.setSpawnLimit(SpawnCategory.WATER_ANIMAL, -1);
    }

    @Test
    void miscAndNullRejected() {
        World w = Bukkit.getWorlds().get(0);
        assertThrows(IllegalArgumentException.class, () -> w.getSpawnLimit(SpawnCategory.MISC));
        assertThrows(IllegalArgumentException.class, () -> w.setSpawnLimit(null, 1));
    }

    @Test
    void playerCountMatchesPlayers() {
        World w = Bukkit.getWorlds().get(0);
        assertEquals(w.getPlayers().size(), w.getPlayerCount());
    }

    @Test
    void pvpAndSpawnFlagsArePerWorld() {
        World w = Bukkit.getWorlds().get(0);
        boolean pvp = w.getPVP();
        w.setPVP(!pvp);
        assertEquals(!pvp, w.getPVP());
        w.setPVP(pvp);
        w.setSpawnFlags(false, true);
        assertEquals(false, w.getAllowMonsters());
        assertEquals(true, w.getAllowAnimals());
        w.setSpawnFlags(true, true);
    }

    @Test
    void voidDamageDefaultsMatchPaperConfig() {
        World w = Bukkit.getWorlds().get(0);
        assertEquals(true, w.isVoidDamageEnabled());
        assertEquals(4.0F, w.getVoidDamageAmount());
        assertEquals(-64.0, w.getVoidDamageMinBuildHeightOffset());
        w.setVoidDamageAmount(7.5F);
        assertEquals(7.5F, w.getVoidDamageAmount());
        w.setVoidDamageAmount(4.0F);
    }

    @Test
    void ticksPerSpawnDefaultsAndOverride() {
        World w = Bukkit.getWorlds().get(0);
        assertEquals(400L, w.getTicksPerAnimalSpawns());
        assertEquals(1L, w.getTicksPerMonsterSpawns());
        w.setTicksPerMonsterSpawns(20);
        assertEquals(20L, w.getTicksPerSpawns(SpawnCategory.MONSTER));
        w.setTicksPerSpawns(SpawnCategory.MONSTER, 1);
        assertThrows(IllegalArgumentException.class, () -> w.getTicksPerSpawns(SpawnCategory.MISC));
    }
}
