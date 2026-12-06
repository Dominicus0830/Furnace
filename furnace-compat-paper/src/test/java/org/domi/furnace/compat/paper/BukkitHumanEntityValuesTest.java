package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.MainHand;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper 1.21.1 HumanEntity 값(허기·회복 주기·마법 부여 씨앗·잠·공격 충전·주 손·재사용 대기·마지막 죽은 곳). 몸통은 Paper CraftHumanEntity 와 같다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitHumanEntityValuesTest {

    FurnaceTestServer server;
    TestPlayer tp;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Human");
        server.tick(3);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void foodValuesAndRates() {
        Player p = Compat.player(tp.player());
        assertEquals(5.0F, p.getSaturation(), "바닐라 FoodData 기본 포화");
        p.setSaturation(2.5F);
        assertEquals(2.5F, p.getSaturation());
        p.setExhaustion(1.25F);
        assertEquals(1.25F, p.getExhaustion());
        assertEquals(10, p.getSaturatedRegenRate());
        assertEquals(80, p.getUnsaturatedRegenRate());
        assertEquals(80, p.getStarvationRate());
        p.setSaturatedRegenRate(5);
        p.setUnsaturatedRegenRate(40);
        p.setStarvationRate(20);
        assertEquals(5, p.getSaturatedRegenRate());
        assertEquals(40, p.getUnsaturatedRegenRate());
        assertEquals(20, p.getStarvationRate());
        p.setSaturatedRegenRate(10);
        p.setUnsaturatedRegenRate(80);
        p.setStarvationRate(80);
        p.setSaturation(5.0F);
        p.setExhaustion(0.0F);
    }

    @Test
    void playerFields() {
        Player p = Compat.player(tp.player());
        p.setEnchantmentSeed(1234);
        assertEquals(1234, p.getEnchantmentSeed());
        assertEquals(0, p.getSleepTicks());
        assertFalse(p.isDeeplySleeping());
        var e = assertThrows(IllegalStateException.class, p::getBedLocation);
        assertEquals("Not sleeping", e.getMessage());
        assertEquals(MainHand.RIGHT, p.getMainHand(), "클라이언트 설정 기본 오른손");
        assertFalse(p.isBlocking());
        assertFalse(p.isHandRaised());
        float charge = p.getAttackCooldown();
        assertTrue(charge >= 0.0F && charge <= 1.0F);
        assertEquals(5.0F, p.getCooldownPeriod(), 1e-4, "기본 공격 속도 4 → 20 / 4");
        p.resetCooldown();
        assertEquals(0.1F, p.getCooledAttackStrength(0.5F), 1e-4, "(0 + 0.5) / 5");
    }

    @Test
    void itemCooldowns() {
        Player p = Compat.player(tp.player());
        assertFalse(p.hasCooldown(Material.ENDER_PEARL));
        p.setCooldown(Material.ENDER_PEARL, 20);
        assertTrue(p.hasCooldown(Material.ENDER_PEARL));
        assertEquals(20, p.getCooldown(Material.ENDER_PEARL));
        // 대기는 플레이어 틱마다 준다 — 접속한 플레이어가 region 에 들어가기까지는 벽시계로 걸린다(부하 걸린 CI 에선 틱 100 번으로도 모자랐다)
        long until = System.nanoTime() + 15_000_000_000L;
        while (p.getCooldown(Material.ENDER_PEARL) == 20 && System.nanoTime() < until) {
            server.tick();
            java.util.concurrent.locks.LockSupport.parkNanos(10_000_000L);
        }
        int left = p.getCooldown(Material.ENDER_PEARL);
        assertTrue(left > 0 && left < 20, "틱마다 줄어든다: " + left);
        p.setCooldown(Material.ENDER_PEARL, 0);
        assertEquals(0, p.getCooldown(Material.ENDER_PEARL));
        var e = assertThrows(IllegalArgumentException.class, () -> p.setCooldown(Material.ENDER_PEARL, -1));
        assertEquals("Cannot have negative cooldown", e.getMessage());
        e = assertThrows(IllegalArgumentException.class, () -> p.getCooldown(Material.WATER));
        assertEquals("Material WATER is not an item", e.getMessage());
    }

    @Test
    void lastDeathLocation() {
        Player p = Compat.player(tp.player());
        assertNull(p.getLastDeathLocation());
        p.setLastDeathLocation(new Location(p.getWorld(), 10.7, 64.2, -3.5));
        Location at = p.getLastDeathLocation();
        assertEquals(p.getWorld(), at.getWorld());
        assertEquals(10, at.getX());
        assertEquals(64, at.getY());
        assertEquals(-4, at.getZ());
        p.setLastDeathLocation(null);
        assertNull(p.getLastDeathLocation());
    }
}
