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

            assertFalse(tm.stepGameIfFrozen(3), "정지 중이 아니면 걸음을 받지 않는다");
            tm.setFrozen(true);
            assertTrue(tm.isFrozen());
            assertTrue(server.internals().tickState().frozen());
            assertFalse(tm.isRunningNormally());
            assertTrue(tm.stepGameIfFrozen(5));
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

    @Test
    void virtualBorderBlockDataConsumerAndWorldRules() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            org.bukkit.WorldBorder border = Bukkit.createWorldBorder();
            assertNull(border.getWorld());
            assertEquals(5.9999968E7D, border.getSize(), 1.0);
            border.setSize(100.0);
            border.setCenter(10.0, -20.0);
            assertEquals(100.0, border.getSize());
            assertEquals(10.0, border.getCenter().getX());
            assertEquals(-20.0, border.getCenter().getZ());
            border.setDamageAmount(1.5);
            assertEquals(1.5, border.getDamageAmount());
            org.bukkit.WorldBorder other = Bukkit.createWorldBorder();
            assertEquals(5.9999968E7D, other.getSize(), 1.0, "경계마다 따로다");

            org.bukkit.block.data.BlockData[] seen = new org.bukkit.block.data.BlockData[1];
            org.bukkit.block.data.BlockData data = Bukkit.createBlockData(org.bukkit.Material.STONE, d -> seen[0] = d);
            assertSame(data, seen[0], "consumer 는 돌려주는 객체를 받는다");
            java.util.function.Consumer<org.bukkit.block.data.BlockData> none = null;
            assertEquals(org.bukkit.Material.STONE, Bukkit.createBlockData(org.bukkit.Material.STONE, none).getMaterial());

            assertFalse(Bukkit.unloadWorld((org.bukkit.World) null, true));
            assertFalse(Bukkit.unloadWorld("no_such_world", true));
            assertFalse(Bukkit.unloadWorld(Bukkit.getWorlds().get(0), false), "오버월드는 내릴 수 없다");
            Bukkit.savePlayers();
        }
    }

    @Test
    void liveSettingsAndServerIcon() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            assertFalse(Bukkit.isWhitelistEnforced());
            Bukkit.setWhitelistEnforced(true);
            assertTrue(Bukkit.isWhitelistEnforced());
            assertFalse(server.internals().settings().get().enforceWhitelist, "server.properties 는 그대로(Paper 와 같음)");
            Bukkit.setWhitelistEnforced(false);

            // 로그인 맥락(네트워크)이 올라온 뒤에만 MOTD·최대 인원을 바꿀 수 있다
            server.join("MotdProbe");
            int before = Bukkit.getMaxPlayers();
            Bukkit.setMaxPlayers(before + 7);
            assertEquals(before + 7, Bukkit.getMaxPlayers());
            Bukkit.setMotd("§aHello");
            assertEquals("§aHello", Bukkit.getMotd());
            Bukkit.motd(net.kyori.adventure.text.Component.text("Hi", net.kyori.adventure.text.format.NamedTextColor.RED));
            assertEquals("§cHi", Bukkit.getMotd());
            assertThrows(IllegalArgumentException.class, () -> Bukkit.setMotd(null));

            assertNull(Bukkit.getServerIcon().getData());   // Paper: 아이콘 파일이 없으면 빈 CraftIconCache(null 아님)
            java.awt.image.BufferedImage ok = new java.awt.image.BufferedImage(64, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            org.bukkit.util.CachedServerIcon icon = Bukkit.loadServerIcon(ok);
            assertTrue(icon.getData().startsWith("data:image/png;base64,"));
            assertFalse(icon.isEmpty());
            IllegalArgumentException wide = assertThrows(IllegalArgumentException.class,
                    () -> Bukkit.loadServerIcon(new java.awt.image.BufferedImage(32, 64, java.awt.image.BufferedImage.TYPE_INT_ARGB)));
            assertEquals("Must be 64 pixels wide", wide.getMessage());
            IllegalArgumentException tall = assertThrows(IllegalArgumentException.class,
                    () -> Bukkit.loadServerIcon(new java.awt.image.BufferedImage(64, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB)));
            assertEquals("Must be 64 pixels high", tall.getMessage());
            assertThrows(IllegalArgumentException.class, () -> Bukkit.loadServerIcon(new java.io.File("/no/such/server-icon.png")));
        }
    }
}
