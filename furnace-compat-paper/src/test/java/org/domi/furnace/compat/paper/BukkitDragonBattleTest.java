package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarFlag;
import org.bukkit.boss.DragonBattle;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** 드래곤 전투(Paper World#getEnderDragonBattle·CraftDragonBattle)와 전투 보스바. */
class BukkitDragonBattleTest {

    private static <T> T onRegion(World bw, int x, int z, java.util.function.Supplier<T> task) throws Exception {
        var fw = ((org.bukkit.craftbukkit.CraftWorld) bw).furnaceHandle();
        assertTrue(fw.loadChunkAsync(x >> 4, z >> 4, true).get(60, java.util.concurrent.TimeUnit.SECONDS));
        return fw.scheduler(new org.domi.furnace.api.world.BlockPos(x, 0, z)).submit(task).get(60, java.util.concurrent.TimeUnit.SECONDS);
    }

    @Test
    void endWorldHasALiveBattle() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).multiWorld(true).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            World end = Bukkit.createWorld(new WorldCreator("battle").environment(World.Environment.THE_END));
            assertNull(Bukkit.getWorlds().get(0).getEnderDragonBattle(), "오버월드에는 전투가 없다");
            DragonBattle battle = null;
            for (int i = 0; i < 300 && battle == null; i++) {
                battle = onRegion(end, 0, 0, end::getEnderDragonBattle);
                if (battle == null) Thread.sleep(100);
            }
            assertNotNull(battle, "엔드 (0,0) 주인이 전투를 만든다");
            DragonBattle b = battle;
            assertEquals(b, end.getEnderDragonBattle());
            onRegion(end, 0, 0, () -> {
                assertEquals(DragonBattle.RespawnPhase.NONE, b.getRespawnPhase());
                assertFalse(b.setRespawnPhase(DragonBattle.RespawnPhase.START), "부활 중이 아니면 거짓");
                assertThrows(IllegalArgumentException.class, () -> b.setRespawnPhase(DragonBattle.RespawnPhase.NONE));
                assertEquals(0, b.getGatewayCount());
                assertFalse(b.initiateRespawn(java.util.List.of()), "처치된 적이 없으면 부활하지 않는다");
                b.setPreviouslyKilled(true);
                assertTrue(b.hasBeenPreviouslyKilled());
                b.setPreviouslyKilled(false);
                var bar = b.getBossBar();
                assertEquals("Ender Dragon", bar.getTitle());
                assertEquals(BarColor.PINK, bar.getColor());
                assertTrue(bar.hasFlag(BarFlag.PLAY_BOSS_MUSIC));
                assertTrue(bar.hasFlag(BarFlag.CREATE_FOG));
                assertFalse(bar.hasFlag(BarFlag.DARKEN_SKY));
                bar.setColor(BarColor.BLUE);
                assertEquals(BarColor.BLUE, b.getBossBar().getColor(), "막대는 전투 것 하나");
                return null;
            });
        }
    }
}
