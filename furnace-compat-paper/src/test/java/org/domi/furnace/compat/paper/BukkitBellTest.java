package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Material;
import org.bukkit.block.Bell;
import org.bukkit.block.BlockFace;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Bell: 놓이지 않은 상태는 Paper 처럼 ring 이 false, 값은 처음 값, 비 직교 면은 IllegalArgumentException. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitBellTest {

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
    void unplacedBellDefaultsAndRingRules() {
        var bell = (Bell) Material.BELL.createBlockData().createBlockState();
        assertFalse(bell.isShaking());
        assertEquals(0, bell.getShakingTicks());
        assertFalse(bell.isResonating());
        assertEquals(0, bell.getResonatingTicks());
        assertFalse(bell.ring());
        assertFalse(bell.ring(BlockFace.NORTH));
        assertThrows(IllegalArgumentException.class, () -> bell.ring(BlockFace.NORTH_EAST));
    }
}
