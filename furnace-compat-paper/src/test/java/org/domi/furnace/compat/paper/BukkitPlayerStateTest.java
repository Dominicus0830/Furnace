package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import net.kyori.adventure.util.TriState;
import org.junit.jupiter.api.*;

/** Paper 1.21.1 Player 상태(전 게임 모드·브랜드·크레딧·워든 경고·나침반·비행 낙하 피해·쉼 시간·패킷만 보내기). 몸통은 Paper CraftPlayer 와 같다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitPlayerStateTest {

    FurnaceTestServer server;
    TestPlayer tp;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.awaitPlayersTicking();
        tp = server.join("State");
        server.tick(3);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void wardenTrackerAndCredits() {
        Player p = Compat.player(tp.player());
        assertFalse(p.hasSeenWinScreen());
        p.setHasSeenWinScreen(true);
        assertTrue(p.hasSeenWinScreen());
        p.setHasSeenWinScreen(false);

        p.setWardenWarningCooldown(-5);
        assertEquals(0, p.getWardenWarningCooldown(), "Paper: 음수는 0");
        p.setWardenWarningLevel(9);
        assertEquals(4, p.getWardenWarningLevel(), "바닐라 setWarningLevel 은 0~4 로 자른다");
        p.setWardenWarningLevel(1);
        p.increaseWardenWarningLevel();
        assertEquals(2, p.getWardenWarningLevel());
        assertEquals(200, p.getWardenWarningCooldown(), "바닐라 WARNING_LEVEL_INCREASE_COOLDOWN");
        assertEquals(0, p.getWardenTimeSinceLastWarning());
        p.increaseWardenWarningLevel();
        assertEquals(2, p.getWardenWarningLevel(), "대기 중엔 오르지 않는다");
        p.setWardenTimeSinceLastWarning(77);
        assertEquals(77, p.getWardenTimeSinceLastWarning());
        p.setWardenWarningLevel(0);
        p.setWardenWarningCooldown(0);
    }

    @Test
    void compassTargetFollowsTheLastSpawnPacket() {
        Player p = Compat.player(tp.player());
        Location first = p.getCompassTarget();
        assertNotNull(first, "접속 때 보낸 기본 스폰 위치");
        p.setCompassTarget(new Location(p.getWorld(), 100.7, 70.2, -20.5, 45.0F, 0.0F));
        Location t = p.getCompassTarget();   // Paper: 보내는 호출 안에서 바뀐다(틱·네트워크를 기다리지 않는다)
        assertEquals(100, t.getX());
        assertEquals(70, t.getY());
        assertEquals(-21, t.getZ());
        assertEquals(p.getWorld(), t.getWorld());
        assertThrows(IllegalArgumentException.class, () -> p.setCompassTarget(null));
    }

    @Test
    void miscValues() {
        Player p = Compat.player(tp.player());
        assertEquals(TriState.NOT_SET, p.hasFlyingFallDamage());
        p.setFlyingFallDamage(TriState.TRUE);
        assertEquals(TriState.TRUE, p.hasFlyingFallDamage());
        p.setFlyingFallDamage(TriState.NOT_SET);
        p.resetIdleDuration();
        assertTrue(p.getIdleDuration().toMillis() < 5_000);
        assertTrue(p.isAllowingServerListings(), "시험 클라이언트 기본 허락");
        GameMode before = p.getGameMode();
        p.setGameMode(before == GameMode.CREATIVE ? GameMode.SURVIVAL : GameMode.CREATIVE);
        server.tick();
        assertEquals(before, p.getPreviousGameMode());
        p.setGameMode(before);
        server.tick();
        assertThrows(IllegalArgumentException.class, () -> p.sendExperienceChange(2.0F));
        assertDoesNotThrow(() -> {
            p.sendExperienceChange(0.5F, 3);
            p.sendHealthUpdate();
            p.sendHealthUpdate(10.0, 5, 1.0F);
            p.showWinScreen();
            p.showDemoScreen();
            p.showElderGuardian(true);
        });
    }
}
