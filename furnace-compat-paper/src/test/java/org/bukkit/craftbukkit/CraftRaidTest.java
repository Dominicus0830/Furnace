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
        org.bukkit.Raid raid = world.getRaid(41);
        assertNotNull(raid);
        assertEquals(41, raid.getId());
        assertNull(world.getRaid(42));
        assertEquals(1, world.getRaids().size());
        assertEquals(raid, world.getRaids().get(0));
        assertEquals(raid, world.locateNearestRaid(new org.bukkit.Location(world, 12, -60, 12), 20));
        assertNull(world.locateNearestRaid(new org.bukkit.Location(world, 100, -60, 100), 20));
        assertThrows(IllegalArgumentException.class, () -> world.locateNearestRaid(null, 5));
        assertThrows(IllegalArgumentException.class, () -> world.locateNearestRaid(new org.bukkit.Location(world, 0, 0, 0), -1));
    }

    @Test
    void readsNeedTheOwnerThreadAndWritesAreScheduled() {
        org.bukkit.Raid raid = world.getRaid(41);
        assertThrows(ThreadOwnershipException.class, raid::isStarted);
        assertThrows(IllegalArgumentException.class, () -> raid.setBadOmenLevel(6));
        assertThrows(IllegalArgumentException.class, () -> raid.setBadOmenLevel(-1));
        server.onRegion(spot, () -> {
            assertFalse(raid.isStarted());
            assertEquals(0, raid.getActiveTicks());
            assertEquals(org.bukkit.Raid.RaidStatus.ONGOING, raid.getStatus());
            assertEquals(0, raid.getSpawnedGroups());
            assertEquals(raid.getTotalWaves() + 0, raid.getTotalGroups());
            assertTrue(raid.getHeroes().isEmpty());
            assertTrue(raid.getRaiders().isEmpty());
            assertEquals(8, raid.getLocation().getBlockX());
            raid.setBadOmenLevel(3);
            assertEquals(3, raid.getBadOmenLevel());
            assertEquals(raid.getTotalWaves() + 1, raid.getTotalGroups(), "징조 2 단계 이상이면 보너스 파도");
            return null;
        });
        raid.setBadOmenLevel(2);   // 소유 스레드가 아니면 예약된다
        server.tick(2);
        server.onRegion(spot, () -> {
            assertEquals(2, raid.getBadOmenLevel());
            return null;
        });
    }

    @Test
    void bossBarAndPdcReachTheRaid() {
        org.bukkit.Raid raid = world.getRaid(41);
        NamespacedKey key = new NamespacedKey("furn", "mark");
        server.onRegion(spot, () -> {
            var bar = raid.getBossBar();
            assertEquals(BarColor.RED, bar.getColor());
            assertEquals(BarStyle.SEGMENTED_10, bar.getStyle());
            assertFalse(bar.hasFlag(BarFlag.DARKEN_SKY));
            bar.setColor(BarColor.BLUE);
            bar.setStyle(BarStyle.SOLID);
            bar.addFlag(BarFlag.DARKEN_SKY);
            bar.setVisible(false);
            assertThrows(IllegalArgumentException.class, () -> bar.setProgress(1.5));
            var again = raid.getBossBar();
            assertEquals(BarColor.BLUE, again.getColor());
            assertEquals(BarStyle.SOLID, again.getStyle());
            assertTrue(again.hasFlag(BarFlag.DARKEN_SKY));
            assertFalse(again.isVisible());
            // 마을 안 플레이어는 틱마다 막대에 붙는다(바닐라 updatePlayers) — 지우면 비고, 접속 중인 플레이어를 다시 붙일 수 있다
            again.removeAll();
            assertTrue(again.getPlayers().isEmpty());
            again.addPlayer(Bukkit.getPlayer("Raider"));
            assertEquals(1, again.getPlayers().size());
            again.removePlayer(Bukkit.getPlayer("Raider"));
            assertTrue(again.getPlayers().isEmpty());
            raid.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, 9);
            assertEquals(9, raid.getPersistentDataContainer().get(key, PersistentDataType.INTEGER));
            return null;
        });
    }
}
