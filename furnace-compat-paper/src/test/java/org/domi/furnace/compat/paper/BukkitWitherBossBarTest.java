package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarFlag;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Wither;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** 위더 보스바(Paper CraftWither#getBossBar) — 서버 위더 막대를 그대로 읽고 고친다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitWitherBossBarTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("McWither");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    @Test
    void witherBarIsLive() {
        Wither w = (Wither) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.WITHER));
        try {
            owner(() -> {
                BossBar bar = ((org.bukkit.craftbukkit.entity.CraftWither) w).getBossBar();
                assertSame(bar, ((org.bukkit.craftbukkit.entity.CraftWither) w).getBossBar());
                assertEquals("Wither", bar.getTitle());
                assertEquals(BarColor.PURPLE, bar.getColor());
                assertEquals(BarStyle.SOLID, bar.getStyle());
                assertTrue(bar.hasFlag(BarFlag.DARKEN_SKY));
                assertFalse(bar.hasFlag(BarFlag.PLAY_BOSS_MUSIC));
                assertTrue(bar.isVisible());
                w.setCustomName("Boss");
                assertEquals("Boss", bar.getTitle());   // 바닐라 setCustomName → bossEvent.setName
                bar.setColor(BarColor.RED);
                bar.setStyle(BarStyle.SEGMENTED_6);
                bar.addFlag(BarFlag.CREATE_FOG);
                bar.removeFlag(BarFlag.DARKEN_SKY);
                bar.setProgress(0.25);
                assertEquals(BarColor.RED, bar.getColor());
                assertEquals(BarStyle.SEGMENTED_6, bar.getStyle());
                assertTrue(bar.hasFlag(BarFlag.CREATE_FOG));
                assertFalse(bar.hasFlag(BarFlag.DARKEN_SKY));
                assertEquals(0.25, bar.getProgress(), 1e-6);
                bar.removeAll();
                assertTrue(bar.getPlayers().isEmpty());
                bar.addPlayer(Bukkit.getPlayer("McWither"));
                assertEquals(1, bar.getPlayers().size());
                bar.setVisible(false);
                assertFalse(bar.isVisible());
                assertEquals(1, bar.getPlayers().size());   // 숨겨도 목록은 그대로
                bar.removePlayer(Bukkit.getPlayer("McWither"));
                assertTrue(bar.getPlayers().isEmpty());
                return null;
            });
        } finally {
            owner(() -> { w.remove(); return null; });
        }
    }
}
