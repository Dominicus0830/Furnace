package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.Objective;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/**
 * Bukkit 통계 읽기·쓰기: Paper CraftStatistic 의 검사 순서·문구, 늘리기 = 지금 값 + n, 정하면 그 통계 기준 점수도 같은 값, 접속 안 한 사람은 저장 파일.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitStatisticTest {

    FurnaceTestServer server;
    TestPlayer tp;
    Player player;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Stat");
        server.tick(3);
        player = Compat.player(tp.player());
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void untypedReadWrite() {
        player.setStatistic(Statistic.JUMP, 5);
        assertEquals(5, player.getStatistic(Statistic.JUMP));
        player.incrementStatistic(Statistic.JUMP);
        player.incrementStatistic(Statistic.JUMP, 4);
        assertEquals(10, player.getStatistic(Statistic.JUMP));
        player.decrementStatistic(Statistic.JUMP, 3);
        assertEquals(7, player.getStatistic(Statistic.JUMP));
        var below = assertThrows(IllegalArgumentException.class, () -> player.decrementStatistic(Statistic.JUMP, 8));
        assertEquals("Value must be greater than or equal to 0", below.getMessage());
        assertEquals("Amount must be greater than 0", assertThrows(IllegalArgumentException.class, () -> player.incrementStatistic(Statistic.JUMP, 0)).getMessage());
        assertEquals("Must supply additional parameter for this statistic",
                assertThrows(IllegalArgumentException.class, () -> player.getStatistic(Statistic.MINE_BLOCK)).getMessage());
        player.setStatistic(Statistic.PLAY_ONE_MINUTE, 1200);   // 바닐라 이름 play_time
        assertEquals(1200, player.getStatistic(Statistic.PLAY_ONE_MINUTE));
    }

    @Test
    void materialAndEntity() {
        player.setStatistic(Statistic.MINE_BLOCK, Material.STONE, 3);
        player.incrementStatistic(Statistic.MINE_BLOCK, Material.STONE);
        assertEquals(4, player.getStatistic(Statistic.MINE_BLOCK, Material.STONE));
        assertEquals(0, player.getStatistic(Statistic.MINE_BLOCK, Material.DIRT));
        assertEquals("The supplied Material DIAMOND does not have a corresponding statistic",
                assertThrows(IllegalArgumentException.class, () -> player.getStatistic(Statistic.MINE_BLOCK, Material.DIAMOND)).getMessage());
        assertEquals("This statistic does not take a Material parameter",
                assertThrows(IllegalArgumentException.class, () -> player.getStatistic(Statistic.JUMP, Material.STONE)).getMessage());
        player.incrementStatistic(Statistic.PICKUP, Material.DIAMOND, 2);
        assertEquals(2, player.getStatistic(Statistic.PICKUP, Material.DIAMOND));

        player.incrementStatistic(Statistic.KILL_ENTITY, EntityType.ZOMBIE, 2);
        assertEquals(2, player.getStatistic(Statistic.KILL_ENTITY, EntityType.ZOMBIE));
        assertEquals("This statistic does not take an EntityType parameter",
                assertThrows(IllegalArgumentException.class, () -> player.getStatistic(Statistic.MINE_BLOCK, EntityType.ZOMBIE)).getMessage());
        assertEquals("EntityType cannot be null",
                assertThrows(IllegalArgumentException.class, () -> player.getStatistic(Statistic.KILL_ENTITY, (EntityType) null)).getMessage());
    }

    @Test
    void settingUpdatesStatisticObjectives() {
        Objective o = server.onGlobal(() -> Bukkit.getScoreboardManager().getMainScoreboard()
                .registerNewObjective("stat_jump", Criteria.statistic(Statistic.FISH_CAUGHT), net.kyori.adventure.text.Component.text("jumps")));
        try {
            player.setStatistic(Statistic.FISH_CAUGHT, 9);
            assertEquals(9, o.getScore(player).getScore(), "Paper: 정한 값이 그 통계 기준 점수가 된다");
        } finally {
            server.onGlobal(() -> { o.unregister(); return null; });
        }
    }

    @Test
    void offlinePlayerUsesSaveFile() {
        OfflinePlayer off = Bukkit.getOfflinePlayer(UUID.fromString("00000000-0000-0000-0000-00000000beef"));
        assertFalse(off.isOnline());
        off.setStatistic(Statistic.DEATHS, 4);
        assertEquals(4, off.getStatistic(Statistic.DEATHS));
        off.incrementStatistic(Statistic.DEATHS);
        assertEquals(5, Bukkit.getOfflinePlayer(off.getUniqueId()).getStatistic(Statistic.DEATHS), "파일에 바로 저장한다");
    }
}
