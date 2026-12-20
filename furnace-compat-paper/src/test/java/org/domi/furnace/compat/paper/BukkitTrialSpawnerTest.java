package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Material;
import org.bukkit.block.TrialSpawner;
import org.bukkit.entity.EntityType;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** TrialSpawner: 기본값은 바닐라 처음 값, 쓴 값은 사본 NBT 로 왕복, 불길한 설정은 일반 설정 위에 덮어쓴다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitTrialSpawnerTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.tick(3);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void defaultsMatchVanilla() {
        var ts = (TrialSpawner) Material.TRIAL_SPAWNER.createBlockData().createBlockState();
        assertEquals(14, ts.getRequiredPlayerRange());
        assertEquals(36000, ts.getCooldownLength());
        assertFalse(ts.isOminous());
        var n = ts.getNormalConfiguration();
        assertEquals(4, n.getSpawnRange());
        assertEquals(6.0f, n.getBaseSpawnsBeforeCooldown());
        assertEquals(2.0f, n.getBaseSimultaneousEntities());
        assertEquals(2.0f, n.getAdditionalSpawnsBeforeCooldown());
        assertEquals(1.0f, n.getAdditionalSimultaneousEntities());
        assertEquals(40, n.getDelay());
        assertNull(n.getSpawnedType());
        assertTrue(ts.getTrackedPlayers().isEmpty());
    }

    @Test
    void valuesRoundTripAndOminousInheritsNormal() {
        var ts = (TrialSpawner) Material.TRIAL_SPAWNER.createBlockData().createBlockState();
        ts.setRequiredPlayerRange(20);
        ts.setCooldownLength(100);
        ts.getNormalConfiguration().setBaseSpawnsBeforeCooldown(9f);
        ts.getNormalConfiguration().setSpawnedType(EntityType.ZOMBIE);
        assertThrows(IllegalArgumentException.class, () -> ts.getNormalConfiguration().setDelay(-1));
        var copy = (TrialSpawner) ((org.bukkit.craftbukkit.block.CraftBlockEntityState) ts).copy();
        assertEquals(20, copy.getRequiredPlayerRange());
        assertEquals(100, copy.getCooldownLength());
        assertEquals(9f, copy.getNormalConfiguration().getBaseSpawnsBeforeCooldown());
        assertEquals(EntityType.ZOMBIE, copy.getNormalConfiguration().getSpawnedType());
        // 불길한 설정은 쓰지 않았으면 일반 설정을 이어받는다
        assertEquals(20, copy.getOminousConfiguration().getRequiredPlayerRange());
    }
}
