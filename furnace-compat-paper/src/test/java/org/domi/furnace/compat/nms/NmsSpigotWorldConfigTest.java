package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.server.level.ServerLevel;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Level#spigotConfig: Paper 1.21.1 SpigotWorldConfig 기본값(소스 필드 초기화·getInt 기본 인자 대조). */
class NmsSpigotWorldConfigTest {

    private static FurnaceTestServer server;

    @BeforeAll
    static void start() {
        server = FurnaceTestServer.builder().start();
        Bukkit.setServer(CraftServer.INSTANCE);
    }

    @AfterAll
    static void stop() { server.close(); }

    @Test
    void defaultsMatchPaperSpigotWorldConfig() {
        ServerLevel level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
        var c = level.spigotConfig;
        assertSame(c, level.spigotConfig, "월드마다 하나");
        assertEquals(100, c.cactusModifier);
        assertEquals(0.5, c.itemMerge);
        assertEquals(-1, c.expMerge);
        assertEquals(8, c.mobSpawnRange);
        assertEquals(6000, c.itemDespawnRate);
        assertEquals(32, c.animalActivationRange);
        assertEquals(64, c.raiderActivationRange);
        assertEquals(1200, c.wakeUpInactiveAnimalsEvery);
        assertEquals(128, c.playerTrackingRange);
        assertEquals(8, c.hopperTransfer);
        assertEquals(1200, c.arrowDespawnRate);
        assertEquals(1200, c.tridentDespawnRate);
        assertEquals(10387312, c.villageSeed);
        assertEquals(987234911, c.slimeSeed);
        assertNull(c.mineshaftSeed);
        assertNull(c.strongholdSeed);
        assertEquals(0.05F, c.jumpWalkExhaustion);
        assertEquals(6.0F, c.regenExhaustion);
        assertEquals(100, c.maxTntTicksPerTick);
        assertEquals(100000, c.thunderChance);
        assertTrue(c.belowZeroGenerationInExistingChunks);
        assertTrue(c.viewDistance >= 3 && c.viewDistance <= 32);
    }

    @Test
    void moonriseChunkSystemLevelReadsLoadedChunksOnly() {
        ServerLevel level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
        ca.spottedleaf.moonrise.patches.chunk_system.level.ChunkSystemLevel cs = level;
        assertSame(level.moonrise$getEntityLookup(), cs.moonrise$getEntityLookup());
        assertNull(cs.moonrise$getFullChunkIfLoaded(9000, 9000), "안 불러온 청크는 만들지 않고 null");
        assertNull(cs.moonrise$getAnyChunkIfLoaded(9000, 9000));
        assertNull(cs.moonrise$getSpecificChunkIfLoaded(9000, 9000, net.minecraft.world.level.chunk.status.ChunkStatus.EMPTY));
        var lookup = new ca.spottedleaf.moonrise.patches.chunk_system.level.entity.EntityLookup(level);
        cs.moonrise$setEntityLookup(lookup);
        assertSame(lookup, cs.moonrise$getEntityLookup());
        cs.moonrise$midTickTasks();
    }

    @Test
    void moonriseCollisionLevelSectionsFollowTheBuildHeight() {
        ServerLevel level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
        ca.spottedleaf.moonrise.patches.collisions.world.CollisionLevel cl = level;
        assertEquals(level.getMinBuildHeight() >> 4, cl.moonrise$getMinSection());
        assertEquals((level.getMaxBuildHeight() - 1) >> 4, cl.moonrise$getMaxSection(), "Moonrise 는 가장 높은 구역을 포함해 센다");
    }

    @Test
    void moonriseTickThreadChecksSeparateTickThreadsFromOthers() {
        ServerLevel level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
        var tt = ca.spottedleaf.moonrise.common.util.TickThread.class;
        assertFalse(ca.spottedleaf.moonrise.common.util.TickThread.isTickThread(), "시험 스레드는 틱 스레드가 아니다");
        assertFalse(ca.spottedleaf.moonrise.common.util.TickThread.isTickThreadFor(level, 0, 0));
        assertNull(ca.spottedleaf.moonrise.common.util.TickThread.getCurrentTickThread());
        assertThrows(IllegalStateException.class, () -> ca.spottedleaf.moonrise.common.util.TickThread.ensureTickThread("test"));
        assertThrows(IllegalStateException.class, () -> ca.spottedleaf.moonrise.common.util.TickThread.ensureTickThread(level, 0, 0, "test"));
        boolean onGlobal = server.onGlobal(() -> ca.spottedleaf.moonrise.common.util.TickThread.isTickThread());
        assertTrue(onGlobal, "전역 스레드는 틱 스레드");
        assertFalse(ca.spottedleaf.moonrise.common.util.TickThread.isShutdownThread());
        assertNotNull(tt);
    }
}
