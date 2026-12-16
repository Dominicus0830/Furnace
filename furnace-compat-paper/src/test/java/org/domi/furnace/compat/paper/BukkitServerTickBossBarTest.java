package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.ServerTickManager;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarFlag;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.KeyedBossBar;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.Test;

/** Paper Server.getServerTickManager·getTickTimes·getAverageTickTime 와 이름 붙은(저장되는) 보스바 API. */
class BukkitServerTickBossBarTest {

    @Test
    void tickManagerFollowsTickCommandState() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            ServerTickManager tm = Bukkit.getServerTickManager();
            assertEquals(20.0F, tm.getTickRate());
            assertTrue(tm.isRunningNormally());
            assertFalse(tm.isFrozen());
            assertFalse(tm.isSprinting());
            assertFalse(tm.isStepping());
            assertThrows(IllegalArgumentException.class, () -> tm.setTickRate(0.5F));
            tm.setTickRate(40.0F);
            assertEquals(40.0F, tm.getTickRate());
            assertEquals(40.0F, server.internals().tickState().rate());
            tm.setTickRate(20.0F);

            assertFalse(tm.stepGameIfPaused(3), "정지 중이 아니면 걸음을 받지 않는다");
            tm.setFrozen(true);
            assertTrue(tm.isFrozen());
            assertTrue(server.internals().tickState().frozen());
            assertFalse(tm.isRunningNormally());
            assertTrue(tm.stepGameIfPaused(5));
            assertTrue(tm.isStepping());
            assertEquals(5, tm.getFrozenTicksToRun());
            assertTrue(tm.stopStepping());
            assertFalse(tm.stopStepping());
            assertFalse(tm.isStepping());
            tm.setFrozen(false);
            assertFalse(tm.isFrozen());
            assertFalse(tm.stopSprinting());
        }
    }

    @Test
    void tickTimesAreTheSampleWindow() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            assertEquals(100, Bukkit.getTickTimes().length);
            server.internals().tickState().record(2_000_000L);
            long sum = 0;
            for (long n : Bukkit.getTickTimes()) sum += n;
            assertEquals(sum / 100.0 * 1.0E-6, Bukkit.getAverageTickTime(), 1e-9);
            assertTrue(Bukkit.getAverageTickTime() > 0.0);
        }
    }

    @Test
    void keyedBossBarsAreServerBossEvents() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            NamespacedKey key = new NamespacedKey("furnace", "test_bar");
            assertNull(Bukkit.getBossBar(key));
            KeyedBossBar bar = Bukkit.createBossBar(key, "§cBoss", BarColor.RED, BarStyle.SEGMENTED_10, BarFlag.DARKEN_SKY);
            assertEquals(key, bar.getKey());
            assertEquals("§cBoss", bar.getTitle());
            assertEquals(BarColor.RED, bar.getColor());
            assertEquals(BarStyle.SEGMENTED_10, bar.getStyle());
            assertTrue(bar.hasFlag(BarFlag.DARKEN_SKY));
            assertFalse(bar.hasFlag(BarFlag.CREATE_FOG));
            assertTrue(bar.isVisible());
            assertEquals(0.0, bar.getProgress());
            bar.setProgress(0.5);
            assertEquals(0.5, bar.getProgress());
            assertThrows(IllegalArgumentException.class, () -> bar.setProgress(1.5));
            assertTrue(server.internals().customBossEvents().ids().stream().anyMatch(i -> i.toString().equals("furnace:test_bar")),
                    "/bossbar 와 같은 맵에 들어 있다");

            KeyedBossBar again = Bukkit.getBossBar(key);
            assertNotNull(again);
            assertEquals(0.5, again.getProgress());
            List<KeyedBossBar> all = new ArrayList<>();
            for (Iterator<KeyedBossBar> it = Bukkit.getBossBars(); it.hasNext(); ) all.add(it.next());
            assertEquals(1, all.size());
            assertEquals(key, all.get(0).getKey());

            assertTrue(Bukkit.removeBossBar(key));
            assertFalse(Bukkit.removeBossBar(key));
            assertNull(Bukkit.getBossBar(key));
            assertThrows(IllegalArgumentException.class, () -> Bukkit.createBossBar(null, "x", BarColor.RED, BarStyle.SOLID));
        }
    }
}
