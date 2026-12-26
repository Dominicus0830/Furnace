package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Material;
import org.bukkit.block.Jukebox;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** Jukebox: 놓이지 않은 상태는 사본 NBT·사본 인벤토리, 놓인 상태는 진짜 주크박스로 재생·정지·꺼내기. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitJukeboxTest {

    FurnaceTestServer server;
    String dim = "minecraft:overworld";
    BlockPos pos = new BlockPos(5, -20, 5);

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        org.bukkit.Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.tick(3);
        // 데이터 팩 없이 도는 시험 서버에는 아이템 태그가 안 걸려 음반(#music_discs)을 못 알아본다
        if (org.domi.furnace.server.item.ItemContext.tagSet() == null)
            org.domi.furnace.server.item.ItemContext.installTags(org.domi.furnace.server.net.registry.TagSet.load("registries/tags-1.20.1.txt"));
        server.loadChunk(pos.chunkX(), pos.chunkZ());
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void detachedStateKeepsTheRecordInItsSnapshot() {
        var jb = (Jukebox) Material.JUKEBOX.createBlockData().createBlockState();
        assertFalse(jb.hasRecord());
        assertEquals(Material.AIR, jb.getPlaying());
        assertEquals(Material.AIR, jb.getRecord().getType());
        jb.setPlaying(Material.MUSIC_DISC_CAT);
        assertTrue(jb.hasRecord());
        assertEquals(Material.MUSIC_DISC_CAT, jb.getPlaying());
        assertEquals(Material.MUSIC_DISC_CAT, jb.getSnapshotInventory().getRecord().getType());
        jb.getSnapshotInventory().setRecord(new ItemStack(Material.MUSIC_DISC_13));
        assertEquals(Material.MUSIC_DISC_13, jb.getRecord().getType());
        jb.setRecord(null);
        assertFalse(jb.hasRecord());
        assertThrows(IllegalStateException.class, jb::isPlaying);
    }

    @Test
    void placedJukeboxPlaysStopsAndEjects() {
        var block = Compat.block(dim, pos);
        server.onRegion(pos, () -> {
            block.setType(Material.JUKEBOX);
            var jb = (Jukebox) block.getState();
            assertFalse(jb.isPlaying());
            assertFalse(jb.startPlaying());   // 음반 없음
            jb.setRecord(new ItemStack(Material.MUSIC_DISC_CAT));
            assertTrue(jb.update());
            var live = (Jukebox) block.getState();
            assertTrue(live.hasRecord());
            assertTrue(live.isPlaying());     // update 가 노래를 튼다
            live.stopPlaying();
            assertFalse(((Jukebox) block.getState()).isPlaying());
            assertTrue(((Jukebox) block.getState()).startPlaying());
            assertTrue(((Jukebox) block.getState()).isPlaying());
            assertTrue(((Jukebox) block.getState()).eject());
            var after = (Jukebox) block.getState();
            assertFalse(after.hasRecord());
            assertFalse(after.eject());
            assertNull(after.getInventory().getRecord());   // Paper CraftInventory#getItem: 빈 칸은 null
            return null;
        });
    }
}
