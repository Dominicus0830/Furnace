package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper 1.21.1 Player 경험치·걷기/날기 속도·질주. 몸통은 Paper CraftPlayer(바닐라 필드 + 레벨 공식)와 같다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitPlayerExpSpeedTest {

    FurnaceTestServer server;
    TestPlayer tp;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Exp");
        server.tick(3);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void experienceFollowsPaperFormulas() {
        Player p = Compat.player(tp.player());
        p.setExperienceLevelAndProgress(100);
        assertEquals(7, p.getLevel(), "floor(sqrt(109) - 3)");
        assertEquals(21, p.getExperiencePointsNeededForNextLevel(), "바닐라 7 + 2 × 레벨");
        assertEquals(21, p.getExpToLevel());
        assertEquals(9F / 21F, p.getExp(), 1e-6);
        assertEquals(100, p.calculateTotalExperiencePoints());

        p.setExperienceLevelAndProgress(600);
        assertEquals(20, p.getLevel());
        assertEquals(50F / 62F, p.getExp(), 1e-6, "남은 50점 / 37 + 5 × (20 - 15)");
        assertEquals(600, p.calculateTotalExperiencePoints());

        int before = p.getTotalExperience();
        p.setTotalExperience(before + 5);
        assertEquals(before + 5, p.getTotalExperience());
        assertEquals(20, p.getLevel(), "총 경험치 필드만 바뀐다");

        p.giveExpLevels(3);
        assertEquals(23, p.getLevel());
        p.setExp(0.25F);
        assertEquals(0.25F, p.getExp());
        p.setLevel(0);
        p.setExp(0F);

        var e = assertThrows(IllegalArgumentException.class, () -> p.setExp(1.5F));
        assertEquals("Experience progress must be between 0.0 and 1.0 (1.5)", e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> p.setTotalExperience(-1));
        assertEquals("Total experience points must not be negative (-1)", e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> p.setLevel(-2));
        assertEquals("Experience level must not be negative (-2)", e.getMessage());
    }

    @Test
    void speedsAreTwiceTheAbilityValues() {
        Player p = Compat.player(tp.player());
        assertEquals(0.2F, p.getWalkSpeed(), 1e-6);
        assertEquals(0.1F, p.getFlySpeed(), 1e-6);
        p.setWalkSpeed(0.4F);
        p.setFlySpeed(0.5F);
        assertEquals(0.4F, p.getWalkSpeed(), 1e-6);
        assertEquals(0.5F, p.getFlySpeed(), 1e-6);
        server.tick();   // 플레이어 속성 쓰기는 소유 스레드에서(시험 스레드는 주인이 아니다)
        assertEquals(0.2F, p.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED).getBaseValue(), 1e-6, "걷기 속도는 이동 속도 속성 기본값도 바꾼다");
        var e = assertThrows(IllegalArgumentException.class, () -> p.setWalkSpeed(2F));
        assertEquals("Speed value (2.0) need to be between -1f and 1f", e.getMessage());
        p.setWalkSpeed(0.2F);
        p.setFlySpeed(0.1F);
        server.tick();
        assertEquals(0.1F, p.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED).getBaseValue(), 1e-6);
    }

    @Test
    void sprintingAndActionBar() {
        Player p = Compat.player(tp.player());
        p.setSprinting(true);
        assertTrue(p.isSprinting());
        p.setSprinting(false);
        assertFalse(p.isSprinting());
        assertDoesNotThrow(() -> p.sendActionBar((String) null));
        assertDoesNotThrow(() -> p.sendActionBar('&', "&a안녕"));
    }
}
