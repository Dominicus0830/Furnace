package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.bukkit.BanList;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.entity.Player;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/** Bukkit API 밖의 CraftBukkit 메서드(서버·보관함 묶음): NMS·반사로 부르는 플러그인이 예외 대신 Paper 와 같은 값을 받는다. */
class CraftServerSideMembersTest {

    private static Object call(Object target, Class<?> type, String name, Class<?>[] parameters, Object... args) throws Exception {
        var m = type.getDeclaredMethod(name, parameters);
        m.setAccessible(true);
        return m.invoke(target, args);
    }

    private static Object call(Object target, String name) throws Exception { return call(target, target.getClass(), name, new Class<?>[0]); }

    @Test
    void serverOfflinePlayerBanAndTaskMembers() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            TestPlayer tp = server.join("Iris");
            server.tick(2);
            Player p = Compat.player(tp.player());
            CraftServer craft = CraftServer.INSTANCE;

            assertEquals(1, craft.getOnlinePlayers().size());
            assertNotNull(craft.getServerIcon());
            assertNotNull(craft.getPlayerMetadata());
            assertEquals(-1, craft.getBukkitSpawnRadius());
            assertFalse(craft.getCommandBlockOverride("say"));

            var profile = new com.mojang.authlib.GameProfile(p.getUniqueId(), p.getName());
            org.bukkit.craftbukkit.ban.CraftProfileBanList bans = craft.getBanList(BanList.Type.PROFILE);
            bans.addBan(profile, "r", null, "s");
            assertNotNull(bans.getBanEntry(profile));
            assertTrue((boolean) call(bans, bans.getClass(), "isBanned", new Class<?>[] {com.mojang.authlib.GameProfile.class}, profile));
            call(bans, bans.getClass(), "pardon", new Class<?>[] {com.mojang.authlib.GameProfile.class}, profile);
            assertNull(bans.getBanEntry(profile));

            var world = (org.bukkit.craftbukkit.CraftWorld) p.getWorld();
            assertSame(Compat.blockMetadata(), world.getBlockMetadata());
            assertEquals(p.getListeningPluginChannels(), world.getListeningPluginChannels());
            var view = p.openInventory(org.bukkit.Bukkit.createInventory(null, 9));
            var craftView = (org.bukkit.craftbukkit.inventory.CraftInventoryView) view;
            assertTrue(craftView.isInTop(8));
            assertFalse(craftView.isInTop(9));

            // 옛 재료·첫 덜 찬 칸·완성
            assertEquals(org.bukkit.Material.STONE, org.bukkit.craftbukkit.util.CraftLegacy.fromLegacy(org.bukkit.Material.STONE));
            assertEquals(org.bukkit.Material.STONE, org.bukkit.craftbukkit.util.CraftLegacy.fromLegacy(org.bukkit.Material.LEGACY_STONE));
            assertEquals(org.bukkit.craftbukkit.util.CraftMagicNumbers.getItem(org.bukkit.Material.STONE),
                    org.bukkit.craftbukkit.util.CraftMagicNumbers.getItem(org.bukkit.Material.STONE, (short) 0));
            var chest = (org.bukkit.craftbukkit.inventory.CraftInventory) org.bukkit.Bukkit.createInventory(null, 9);
            chest.setItem(2, new org.bukkit.inventory.ItemStack(org.bukkit.Material.STONE, 3));
            assertEquals(2, chest.firstPartial(org.bukkit.Material.STONE));
            assertEquals(-1, chest.firstPartial(org.bukkit.Material.DIRT));
            assertEquals(java.util.List.of("Iris"), craft.tabCompleteChat(p, "ir"));
            assertTrue(craft.tabComplete(org.bukkit.Bukkit.getConsoleSender(), "/he", null, null, true).isEmpty());

            var config = org.bukkit.Bukkit.spigot().getBukkitConfig();
            assertSame(config, org.bukkit.Bukkit.spigot().getBukkitConfig());
            assertEquals(craft.getMonsterSpawnLimit(), config.getInt("spawn-limits.monsters"));
            assertEquals(400, config.getInt("ticks-per.animal-spawns"));
            assertEquals("permissions.yml", config.getString("settings.permissions-file"));
            assertFalse(config.contains("chunk-gc.period-in-ticks"));

            assertEquals("doFireTick", org.bukkit.craftbukkit.CraftWorld.getGameRulesNMS().get("doFireTick").getId());
            assertNotNull(org.bukkit.craftbukkit.CraftWorld.getGameRuleDefinitions().get("randomTickSpeed"));

            var offline = craft.getOfflinePlayer(UUID.randomUUID());
            assertSame(craft, call(offline, "getServer"));
            assertNull(call(offline, "getData"));   // 저장 파일이 없는 플레이어
            assertNotNull(call(offline, "getStatisticManager"));
        }
    }

    /** 다른 패키지의 비공개·패키지 전용 메서드를 플러그인처럼 반사로 부른다. */
    @Test
    void taskAndScoreboardMembers(@org.junit.jupiter.api.io.TempDir java.nio.file.Path tmp) throws Exception {
        var jar = JarCompiler.jar(tmp.resolve("probe.jar"), """
                name: MembersProbe
                version: 1
                main: members.ProbePlugin
                api-version: '1.20'
                """, java.util.Map.of("members.ProbePlugin", """
                package members;
                public final class ProbePlugin extends org.bukkit.plugin.java.JavaPlugin {}
                """));
        try (FurnaceTestServer server = FurnaceTestServer.builder().pluginJar(jar).start()) {
            var scheduler = org.bukkit.Bukkit.getScheduler();
            var plugin = org.bukkit.Bukkit.getPluginManager().getPlugin("MembersProbe");
            Runnable body = () -> { };
            var task = scheduler.runTaskTimer(plugin, body, 100, 50);
            Class<?> type = Class.forName("org.bukkit.craftbukkit.scheduler.CraftTask", false, task.getClass().getClassLoader());
            assertEquals(50L, call(task, type, "getPeriod", new Class<?>[0]));
            assertEquals(body.getClass(), call(task, type, "getTaskClass", new Class<?>[0]));
            long next = (long) call(task, type, "getNextRun", new Class<?>[0]);
            call(task, type, "setNextRun", new Class<?>[] {long.class}, next + 20);
            assertEquals(next + 20, call(task, type, "getNextRun", new Class<?>[0]));
            assertTrue(scheduler.isQueued(task.getTaskId()));
            assertTrue((boolean) call(task, type, "cancel0", new Class<?>[0]));
            assertFalse(scheduler.isQueued(task.getTaskId()));
            var team = CraftServer.INSTANCE.getScoreboardManager().getMainScoreboard().registerNewTeam("red");
            assertEquals(net.minecraft.world.scores.Team.Visibility.NEVER, call(team, team.getClass(), "bukkitToNotch",
                    new Class<?>[] {org.bukkit.scoreboard.NameTagVisibility.class}, org.bukkit.scoreboard.NameTagVisibility.NEVER));
        }
    }
}
