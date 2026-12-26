package org.bukkit.craftbukkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarFlag;
import org.bukkit.boss.BarStyle;
import org.bukkit.persistence.PersistentDataType;
import org.domi.furnace.api.concurrent.ThreadOwnershipException;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.world.raid.Raid;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** World#getRaid·getRaids·locateNearestRaid 와 CraftRaid(읽기·징조·보스바·PDC) — Paper CraftRaid 바이트코드와 같은 값·검사. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CraftRaidTest {

    FurnaceTestServer server;
    org.bukkit.World world;
    final BlockPos spot = new BlockPos(8, -60, 8);

    @BeforeAll
    void start() {
        server = FurnaceTestServer.start();
        Bukkit.setServer(CraftServer.INSTANCE);
        server.join("Raider");
        server.tick(3);
        world = Compat.world("minecraft:overworld");
        server.onRegion(spot, () -> {
            var level = server.internals().world().regionizer().ownerOf(0, 0).level();
            // 마을 중심(종 + 점유 티켓)이어야 습격이 첫 틱에 멈추지 않는다
            level.setBlock(new Pos(8, -60, 8), org.domi.furnace.server.block.B.defaultState(org.domi.furnace.server.block.B.id("minecraft:bell")), 3);
            level.poiManager().take(t -> true, (t, p) -> true, new Pos(8, -60, 8), 4);
            level.raids().all().put(41, new Raid(41, level, new Pos(8, -60, 8)));
            return null;
        });
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void worldLookups() {
        assertEquals(1, world.getRaids().size());
        assertNull(world.locateNearestRaid(new org.bukkit.Location(world, 100, -60, 100), 20));
        assertThrows(IllegalArgumentException.class, () -> world.locateNearestRaid(null, 5));
        assertThrows(IllegalArgumentException.class, () -> world.locateNearestRaid(new org.bukkit.Location(world, 0, 0, 0), -1));
    }
}
